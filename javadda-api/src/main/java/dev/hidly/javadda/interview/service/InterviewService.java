package dev.hidly.javadda.interview.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.interview.data.model.InterviewQuestionResponseDto;
import dev.hidly.javadda.interview.data.dto.LabAnswerRequestDto;
import dev.hidly.javadda.interview.data.dto.LabAnswerResponseDto;
import dev.hidly.javadda.interview.data.dto.PracticeAnswerRequestDto;
import dev.hidly.javadda.interview.data.dto.PracticeAnswerResponseDto;
import dev.hidly.javadda.interview.data.model.PracticeFeedbackResponseDto;
import dev.hidly.javadda.interview.data.model.QuestionSourceDto;
import dev.hidly.javadda.interview.data.entity.InterviewQuestionSet;
import dev.hidly.javadda.interview.data.entity.LabPracticeAnswer;
import dev.hidly.javadda.interview.data.entity.PracticeAnswer;
import dev.hidly.javadda.interview.data.enums.InterviewerPersona;
import dev.hidly.javadda.interview.data.enums.QuestionCategory;
import dev.hidly.javadda.interview.data.enums.QuestionSourceType;
import dev.hidly.javadda.interview.data.exception.QuestionNotFoundException;
import dev.hidly.javadda.interview.data.repository.InterviewQuestionSetRepository;
import dev.hidly.javadda.interview.data.repository.LabPracticeAnswerRepository;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 예상 질문과 면접 연습이에요. 질문은 리포트와 면접관마다 한 번 만들어 리포트의 질문 묶음 하나에 저장하고(AI, 못 쓰면 규칙), 연습 답변은 그 질문의 아이디로 찾아 채점해요.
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
    private final LabPracticeAnswerRepository labPracticeAnswerRepository;
    private final AiService aiService;
    private final ProgressService progressService;
    /** 같은 리포트의 질문을 동시에 두 번 만들지 않아요(미리 만들기와 사용자의 요청이 겹칠 때). */
    private final SingleFlight<List<InterviewQuestionResponseDto>> flights = new SingleFlight<>();

    /** 면접관 한 명의 질문이에요. 저장된 질문 묶음에서 아이디 앞부분으로 골라요. 아직 만들지 않았으면 비어 있어요. */
    private List<InterviewQuestionResponseDto> savedQuestions(Long reportId, InterviewerPersona persona) {
        return questionSetRepository.findByReportId(reportId).map(set -> questionsOf(set, persona)).orElse(List.of());
    }

    private static List<InterviewQuestionResponseDto> questionsOf(InterviewQuestionSet set, InterviewerPersona persona) {
        return set.getQuestions().stream().filter(item -> InterviewerPersona.ofQuestionId(item.getId()) == persona).toList();
    }

    private List<InterviewQuestionResponseDto> questionsOf(User user, AnalysisReport report, InterviewerPersona persona,
                                                           Optional<AiService.AiModel> model, Progress progress, int from, int to) {
        List<InterviewQuestionResponseDto> saved = savedQuestions(report.getId(), persona);
        if (!saved.isEmpty()) {
            return saved;
        }
        progress.stage("writingQuestions", from, to);
        return flights.run(flightKey(report.getId(), persona), progress, running -> writeQuestions(user, report, persona, model, running));
    }

    private static String flightKey(Long reportId, InterviewerPersona persona) {
        return reportId + ":" + persona.getValue();
    }

    /**
     * 리포트를 다 만들면 뒤에서 불러요. 아직 없는 실무 팀장의 예상 질문을 미리 만들어 저장해요. 이미 있거나 만들고 있으면 넘어가요.
     * 다른 면접관의 질문은 그 면접관을 고를 때 만들어요.
     */
    public void prefetch(String email, Long reportId, Optional<AiService.AiModel> model) {
        try {
            if (flights.isRunning(flightKey(reportId, InterviewerPersona.BALANCED)) || !savedQuestions(reportId, InterviewerPersona.BALANCED).isEmpty()) {
                return;
            }
            User user = authService.getUserEntity(email);
            AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
            questionsOf(user, report, InterviewerPersona.BALANCED, model, Progress.none(), 0, 100);
        } catch (RuntimeException e) {
            log.warn("[prefetch] 예상 질문을 미리 만들지 못함: {} {}", reportId, e.getMessage());
        }
    }

    private List<InterviewQuestionResponseDto> writeQuestions(User user, AnalysisReport report, InterviewerPersona persona,
                                                              Optional<AiService.AiModel> model, Progress progress) {
        // 기다리는 사이에 다른 쪽(미리 만들기)이 저장했으면 그것을 써요.
        List<InterviewQuestionResponseDto> saved = savedQuestions(report.getId(), persona);
        if (!saved.isEmpty()) {
            return saved;
        }
        Resume resume = resumeService.findResumeOrPrimary(user, report.getResumeId())
                .orElseThrow(ResumeNotFoundException::new);
        List<String> blogTitles = blogService.findLatestPostTitles(report.getPosting().getCompany().getId(), 3);

        Optional<List<InterviewQuestionResponseDto>> written = interviewAiWriter.writeQuestions(report, resume, blogTitles, persona, model, progress);
        List<InterviewQuestionResponseDto> questions = written
                .orElseGet(() -> ruleQuestions(questionGenerator.generate(report, resume, blogTitles.stream().findFirst()), persona));
        return store(report, persona, questions, written.isPresent() ? model.map(AiService.AiModel::id).orElse(null) : null, true);
    }

    /**
     * AI를 쓸 수 없을 때 규칙으로 만든 질문을 면접관에게 맞춰요. 먼저 묻는 유형의 순서대로 고르고, 아이디에 면접관의 앞부분을 붙여요.
     * 고를 질문이 하나도 없으면 규칙 질문을 그대로 써요.
     */
    static List<InterviewQuestionResponseDto> ruleQuestions(List<InterviewQuestionResponseDto> base, InterviewerPersona persona) {
        if (persona == InterviewerPersona.BALANCED) {
            return base;
        }
        List<InterviewQuestionResponseDto> picked = base.stream()
                .filter(item -> persona.getFocus().contains(item.getCategory()))
                .sorted(Comparator.comparingInt((InterviewQuestionResponseDto item) -> persona.getFocus().indexOf(item.getCategory()))
                        .thenComparing(Comparator.comparingDouble(InterviewQuestionResponseDto::getProbability).reversed()))
                .toList();
        return (picked.isEmpty() ? base : picked).stream()
                .map(item -> InterviewQuestionResponseDto.builder()
                        .id(persona.idPrefix() + item.getId())
                        .question(item.getQuestion())
                        .category(item.getCategory())
                        .probability(item.getProbability())
                        .source(item.getSource())
                        .intent(item.getIntent())
                        .answerPoints(item.getAnswerPoints())
                        .followUp(item.getFollowUp())
                        .build())
                .toList();
    }

    /**
     * 면접관의 질문을 리포트의 질문 묶음에 더해 저장해요. 묶음이 없으면 새로 만들어요.
     * 그 사이에 같은 면접관의 질문이 저장됐으면 그것을 돌려줘서 아이디가 어긋나지 않게 해요.
     * 같은 리포트의 묶음을 동시에 처음 만들었으면(유일 키 충돌) 한 번만 다시 읽어 더해요.
     */
    private List<InterviewQuestionResponseDto> store(AnalysisReport report, InterviewerPersona persona, List<InterviewQuestionResponseDto> questions,
                                                     String aiModel, boolean retry) {
        Optional<InterviewQuestionSet> current = questionSetRepository.findByReportId(report.getId());
        if (current.isPresent()) {
            InterviewQuestionSet set = current.get();
            List<InterviewQuestionResponseDto> mine = questionsOf(set, persona);
            if (!mine.isEmpty()) {
                return mine;
            }
            List<InterviewQuestionResponseDto> merged = new ArrayList<>(set.getQuestions());
            merged.addAll(questions);
            set.setQuestions(merged);
            questionSetRepository.save(set);
            return questions;
        }
        try {
            questionSetRepository.save(InterviewQuestionSet.builder()
                    .report(report)
                    .questions(questions)
                    .aiModel(aiModel)
                    .createdAt(LocalDateTime.now())
                    .build());
        } catch (DataIntegrityViolationException e) {
            if (retry) {
                return store(report, persona, questions, aiModel, false);
            }
            return savedQuestions(report.getId(), persona).isEmpty() ? questions : savedQuestions(report.getId(), persona);
        }
        return questions;
    }

    /** interviewer는 고른 면접관(balanced, friendly, strict)이에요. 비어 있으면 실무 팀장이고, 다른 면접관의 질문은 처음 물을 때 AI로 만들어요. */
    public GlobalResponse<List<InterviewQuestionResponseDto>> getQuestions(String email, Long reportId, String interviewer, String aiModel, String progressId) {
        InterviewerPersona persona = InterviewerPersona.parse(interviewer);
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        return tracked(progress, () -> {
            progress.stage("preparing", 0, 8);
            User user = authService.getUserEntity(email);
            AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
            return GlobalResponse.ok(questionsOf(user, report, persona, model, progress, 8, 98));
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
                .map(answer -> PracticeAnswerResponseDto.of(answer, questions.getOrDefault(answer.getQuestionId(), "")))
                .toList());
    }

    public GlobalResponse<PracticeFeedbackResponseDto> submitAnswer(String email, Long reportId, String questionId,
                                                                    PracticeAnswerRequestDto practiceAnswerRequestDto, String aiModel,
                                                                    String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        return tracked(progress, () -> grade(email, reportId, questionId, practiceAnswerRequestDto, model, progress));
    }

    /**
     * 잡아따 Labs의 기술 면접 답변을 채점해요. 리포트와 서류 없이 질문 글만으로 채점하고, 답과 피드백은 계정에 저장해요.
     * 질문 의도와 답변 포인트가 없어서 AI가 그 질문에 좋은 답의 요소를 스스로 떠올려 봐요. AI를 쓸 수 없으면 규칙으로 채점해요.
     */
    public GlobalResponse<PracticeFeedbackResponseDto> gradeLabAnswer(String email, LabAnswerRequestDto request, String aiModel, String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        return tracked(progress, () -> {
            progress.stage("grading", 5, 97);
            User user = authService.getUserEntity(email);
            String topic = request.getTopic() == null ? "" : request.getTopic().strip();
            InterviewQuestionResponseDto question = InterviewQuestionResponseDto.builder()
                    .id("lab")
                    .question(request.getQuestion().strip())
                    .category(QuestionCategory.TECH)
                    .probability(0)
                    .source(QuestionSourceDto.builder().type(QuestionSourceType.CORPUS).label(topic).build())
                    .intent(topic.isEmpty() ? "" : topic + " 분야의 기술 면접 질문이에요. 개념을 정확히 알고 자기 말로 설명할 수 있는지 봐요.")
                    .answerPoints(List.of())
                    .followUp("")
                    .build();
            String answer = request.getAnswer();
            InterviewerPersona persona = InterviewerPersona.orDefault(request.getInterviewer());
            Optional<PracticeFeedbackResponseDto> graded = interviewAiWriter.grade(question, answer, persona, model, progress);
            PracticeFeedbackResponseDto feedback = graded.orElseGet(() -> answerGrader.grade(question, answer, persona));
            if (feedback.getFollowUp() == null || feedback.getFollowUp().isBlank()) {
                feedback.setFollowUp("방금 설명한 내용을 실제 프로젝트에서 써 본 적이 있나요?");
            }
            labPracticeAnswerRepository.save(LabPracticeAnswer.builder()
                    .user(user)
                    .questionId(request.getQuestionId().strip())
                    .question(question.getQuestion())
                    .topic(topic.isEmpty() ? null : topic)
                    .interviewer(persona.getValue())
                    .answer(answer)
                    .feedback(feedback)
                    .aiModel(graded.isPresent() ? model.map(AiService.AiModel::id).orElse(null) : null)
                    .createdAt(LocalDateTime.now())
                    .build());
            return GlobalResponse.ok(feedback);
        });
    }

    /** 잡아따 Labs 기술 면접에서 답한 기록이에요. 최근 것부터이고, 같은 질문에 여러 번 답했으면 모두 담아요. */
    @Transactional(readOnly = true)
    public GlobalResponse<List<LabAnswerResponseDto>> getLabAnswers(String email) {
        User user = authService.getUserEntity(email);
        return GlobalResponse.ok(labPracticeAnswerRepository.findAllByUserOrderByCreatedAtDescIdDesc(user).stream()
                .map(LabAnswerResponseDto::from)
                .toList());
    }

    private GlobalResponse<PracticeFeedbackResponseDto> grade(String email, Long reportId, String questionId,
                                                              PracticeAnswerRequestDto practiceAnswerRequestDto,
                                                              Optional<AiService.AiModel> model, Progress progress) {
        progress.stage("preparing", 0, 5);
        User user = authService.getUserEntity(email);
        AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
        // 질문을 아직 만들지 않았으면 먼저 만들어요(진행률 앞 절반).
        InterviewQuestionResponseDto question = questionsOf(user, report, InterviewerPersona.ofQuestionId(questionId), model, progress, 5, 50).stream()
                .filter(item -> item.getId().equals(questionId))
                .findFirst()
                .orElseThrow(QuestionNotFoundException::new);
        String answer = practiceAnswerRequestDto.getAnswer();
        InterviewerPersona persona = InterviewerPersona.orDefault(practiceAnswerRequestDto.getInterviewer());

        progress.stage("grading", Math.max(progress.current(), 5), 97);
        Optional<PracticeFeedbackResponseDto> graded = interviewAiWriter.grade(question, answer, persona, model, progress);
        PracticeFeedbackResponseDto feedback = graded.orElseGet(() -> answerGrader.grade(question, answer, persona));
        if (graded.isPresent()) {
            // AI가 빈 칸을 남겼으면 규칙의 문장으로 채워요.
            PracticeFeedbackResponseDto rules = answerGrader.grade(question, answer, persona);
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
                .answer(answer)
                .feedback(feedback)
                .aiModel(graded.isPresent() ? model.map(AiService.AiModel::id).orElse(null) : null)
                .createdAt(LocalDateTime.now())
                .build());
        return GlobalResponse.ok(feedback);
    }
}
