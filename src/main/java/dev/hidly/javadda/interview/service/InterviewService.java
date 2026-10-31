package dev.hidly.javadda.interview.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.interview.data.dto.InterviewQuestionResponseDto;
import dev.hidly.javadda.interview.data.dto.PracticeAnswerRequestDto;
import dev.hidly.javadda.interview.data.dto.PracticeAnswerResponseDto;
import dev.hidly.javadda.interview.data.dto.PracticeFeedbackResponseDto;
import dev.hidly.javadda.interview.data.entity.InterviewQuestionSet;
import dev.hidly.javadda.interview.data.entity.PracticeAnswer;
import dev.hidly.javadda.interview.data.exception.QuestionNotFoundException;
import dev.hidly.javadda.interview.data.repository.InterviewQuestionSetRepository;
import dev.hidly.javadda.interview.data.repository.PracticeAnswerRepository;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.progress.service.ProgressService;
import dev.hidly.javadda.progress.service.SingleFlight;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.service.ReportService;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.resume.data.exception.ResumeNotFoundException;
import dev.hidly.javadda.resume.service.ResumeService;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 예상 질문과 면접 연습이에요. 질문은 리포트마다 한 번 만들어 저장하고(AI, 못 쓰면 규칙), 연습 답변은 그 질문의 아이디로 찾아 채점해요.
 * AI를 부르는 동안 DB 트랜잭션을 잡지 않아요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewService {
    private final AuthService authService;
    private final ReportService reportService;
    private final ResumeService resumeService;
    private final BlogService blogService;
    private final QuestionGenerator questionGenerator;
    private final AnswerGrader answerGrader;
    private final InterviewAiWriter interviewAiWriter;
    private final InterviewQuestionSetRepository questionSetRepository;
    private final PracticeAnswerRepository practiceAnswerRepository;
    private final AiService aiService;
    private final ProgressService progressService;
    /** 같은 리포트의 질문을 동시에 두 번 만들지 않아요(미리 만들기와 사용자의 요청이 겹칠 때). */
    private final SingleFlight<List<InterviewQuestionResponseDto>> flights = new SingleFlight<>();

    private List<InterviewQuestionResponseDto> questionsOf(User user, AnalysisReport report, Optional<AiService.AiModel> model,
                                                           Progress progress, int from, int to) {
        Optional<InterviewQuestionSet> saved = questionSetRepository.findByReportId(report.getId());
        if (saved.isPresent()) {
            return saved.get().getQuestions();
        }
        progress.stage("writingQuestions", from, to);
        return flights.run(String.valueOf(report.getId()), progress, running -> writeQuestions(user, report, model, running, List.of(), null));
    }

    /**
     * 리포트를 다 만들면 뒤에서 불러요. 아직 없는 예상 질문을 미리 만들어 저장해요. 이미 있거나 만들고 있으면 넘어가요.
     */
    public void prefetch(String email, Long reportId, Optional<AiService.AiModel> model) {
        try {
            if (flights.isRunning(String.valueOf(reportId)) || questionSetRepository.findByReportId(reportId).isPresent()) {
                return;
            }
            User user = authService.getUserEntity(email);
            AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
            questionsOf(user, report, model, Progress.none(), 0, 100);
        } catch (RuntimeException e) {
            log.warn("[prefetch] 예상 질문을 미리 만들지 못함: {} {}", reportId, e.getMessage());
        }
    }

    /** avoid는 겹치지 않게 피할 예전 질문, round는 새로 뽑을 때 아이디 뒤에 붙일 회차예요. 처음 만들 때는 비어 있고 null이에요. */
    private List<InterviewQuestionResponseDto> writeQuestions(User user, AnalysisReport report, Optional<AiService.AiModel> model,
                                                              Progress progress, List<String> avoid, String round) {
        // 기다리는 사이에 다른 쪽(미리 만들기)이 저장했으면 그것을 써요.
        Optional<InterviewQuestionSet> saved = questionSetRepository.findByReportId(report.getId());
        if (saved.isPresent()) {
            return saved.get().getQuestions();
        }
        Resume resume = resumeService.findResumeOrPrimary(user, report.getResumeId())
                .orElseThrow(ResumeNotFoundException::new);
        List<String> blogTitles = blogService.findLatestPostTitles(report.getPosting().getCompany().getId(), 3);

        Optional<List<InterviewQuestionResponseDto>> written = interviewAiWriter.writeQuestions(report, resume, blogTitles, avoid, model, progress);
        List<InterviewQuestionResponseDto> questions = written
                .orElseGet(() -> questionGenerator.generate(report, resume, blogTitles.stream().findFirst()));
        // 새로 뽑은 질문은 아이디 뒤에 회차를 붙여요. 아이디가 예전 질문과 같으면 예전 답변이 새 질문에 붙어 보여요.
        if (round != null) {
            questions.forEach(question -> question.setId(question.getId() + "-" + round));
        }
        try {
            questionSetRepository.save(InterviewQuestionSet.builder()
                    .report(report)
                    .questions(questions)
                    .aiModel(written.isPresent() ? model.map(AiService.AiModel::id).orElse(null) : null)
                    .createdAt(LocalDateTime.now())
                    .build());
        } catch (DataIntegrityViolationException e) {
            // 같은 리포트의 질문을 동시에 만들었으면 먼저 저장된 것을 써서 아이디가 어긋나지 않게 해요.
            return questionSetRepository.findByReportId(report.getId()).map(InterviewQuestionSet::getQuestions).orElse(questions);
        }
        return questions;
    }

    public GlobalResponse<List<InterviewQuestionResponseDto>> getQuestions(String email, Long reportId, String aiModel, String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        return tracked(progress, () -> {
            progress.stage("preparing", 0, 8);
            User user = authService.getUserEntity(email);
            AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
            return GlobalResponse.ok(questionsOf(user, report, model, progress, 8, 98));
        });
    }

    /**
     * 예상 질문을 새로 뽑아요. 저장된 질문을 지우고, 예전 질문과 겹치지 않게 AI에 함께 넘겨 다시 만들어요.
     * 지난 답변은 그대로 두고, 새 질문은 아이디 뒤에 회차를 붙여 예전 답변과 섞이지 않게 해요.
     */
    public GlobalResponse<List<InterviewQuestionResponseDto>> regenerateQuestions(String email, Long reportId, String aiModel, String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        return tracked(progress, () -> {
            progress.stage("preparing", 0, 8);
            User user = authService.getUserEntity(email);
            AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
            Optional<InterviewQuestionSet> saved = questionSetRepository.findByReportId(report.getId());
            List<String> previous = saved.map(set -> set.getQuestions().stream().map(InterviewQuestionResponseDto::getQuestion).toList())
                    .orElse(List.of());
            saved.ifPresent(set -> {
                questionSetRepository.delete(set);
                questionSetRepository.flush();
            });
            String round = Long.toString(System.currentTimeMillis() / 1000, 36);
            progress.stage("writingQuestions", 8, 98);
            return GlobalResponse.ok(flights.run(String.valueOf(report.getId()), progress,
                    running -> writeQuestions(user, report, model, running, previous, round)));
        });
    }

    /** 일이 실패하면 진행률을 failed로, 끝나면 done으로 남겨요. */
    private static <T> T tracked(Progress progress, java.util.function.Supplier<T> work) {
        try {
            T result = work.get();
            progress.complete();
            return result;
        } catch (RuntimeException e) {
            progress.fail();
            throw e;
        }
    }

    /**
     * 이 리포트에서 연습한 답변이에요. 최근 것부터이고, 질문마다 여러 번 답했으면 모두 담아요.
     * 질문 글은 저장된 예상 질문에서 찾아 붙이고, 질문이 다시 만들어져 없어졌으면 비워 둬요.
     */
    @Transactional(readOnly = true)
    public GlobalResponse<List<PracticeAnswerResponseDto>> getAnswers(String email, Long reportId) {
        User user = authService.getUserEntity(email);
        AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
        Map<String, String> questions = questionSetRepository.findByReportId(report.getId())
                .map(set -> set.getQuestions().stream()
                        .collect(Collectors.toMap(InterviewQuestionResponseDto::getId, InterviewQuestionResponseDto::getQuestion, (first, second) -> first)))
                .orElse(Map.of());
        return GlobalResponse.ok(practiceAnswerRepository.findAllByReportOrderByCreatedAtDescIdDesc(report).stream()
                // 답할 때 저장한 질문 글을 먼저 쓰고, 그 칸이 없는 예전 답변은 지금 질문에서 찾아요.
                .map(answer -> PracticeAnswerResponseDto.of(answer, answer.getQuestion() != null ? answer.getQuestion() : questions.getOrDefault(answer.getQuestionId(), "")))
                .toList());
    }

    public GlobalResponse<PracticeFeedbackResponseDto> submitAnswer(String email, Long reportId, String questionId,
                                                                    PracticeAnswerRequestDto practiceAnswerRequestDto, String aiModel,
                                                                    String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        return tracked(progress, () -> grade(email, reportId, questionId, practiceAnswerRequestDto, model, progress));
    }

    private GlobalResponse<PracticeFeedbackResponseDto> grade(String email, Long reportId, String questionId,
                                                              PracticeAnswerRequestDto practiceAnswerRequestDto,
                                                              Optional<AiService.AiModel> model, Progress progress) {
        progress.stage("preparing", 0, 5);
        User user = authService.getUserEntity(email);
        AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
        // 질문을 아직 만들지 않았으면 먼저 만들어요(진행률 앞 절반).
        InterviewQuestionResponseDto question = questionsOf(user, report, model, progress, 5, 50).stream()
                .filter(item -> item.getId().equals(questionId))
                .findFirst()
                .orElseThrow(QuestionNotFoundException::new);
        String answer = practiceAnswerRequestDto.getAnswer();

        progress.stage("grading", Math.max(progress.current(), 5), 97);
        Optional<PracticeFeedbackResponseDto> graded = interviewAiWriter.grade(question, answer, model, progress);
        PracticeFeedbackResponseDto feedback = graded.orElseGet(() -> answerGrader.grade(question, answer));
        if (graded.isPresent()) {
            // AI가 빈 칸을 남겼으면 규칙의 문장으로 채워요.
            PracticeFeedbackResponseDto rules = answerGrader.grade(question, answer);
            if (feedback.getGood().isEmpty()) {
                feedback.setGood(rules.getGood());
            }
            if (feedback.getImprove().isEmpty()) {
                feedback.setImprove(rules.getImprove());
            }
            if (feedback.getRephrase().isEmpty()) {
                feedback.setRephrase(rules.getRephrase());
            }
            if (feedback.getModelAnswer() == null || feedback.getModelAnswer().isBlank()) {
                feedback.setModelAnswer(rules.getModelAnswer());
            }
        }
        practiceAnswerRepository.save(PracticeAnswer.builder()
                .report(report)
                .questionId(questionId)
                .question(question.getQuestion())
                .answer(answer)
                .feedback(feedback)
                .aiModel(graded.isPresent() ? model.map(AiService.AiModel::id).orElse(null) : null)
                .createdAt(LocalDateTime.now())
                .build());
        return GlobalResponse.ok(feedback);
    }
}
