package dev.hidly.javadda.interview.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.interview.data.dto.InterviewQuestionResponseDto;
import dev.hidly.javadda.interview.data.dto.PracticeAnswerRequestDto;
import dev.hidly.javadda.interview.data.dto.PracticeFeedbackResponseDto;
import dev.hidly.javadda.interview.data.entity.InterviewQuestionSet;
import dev.hidly.javadda.interview.data.entity.PracticeAnswer;
import dev.hidly.javadda.interview.data.exception.QuestionNotFoundException;
import dev.hidly.javadda.interview.data.repository.InterviewQuestionSetRepository;
import dev.hidly.javadda.interview.data.repository.PracticeAnswerRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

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

    private List<InterviewQuestionResponseDto> questionsOf(User user, AnalysisReport report, Optional<AiService.AiModel> model) {
        Optional<InterviewQuestionSet> saved = questionSetRepository.findByReportId(report.getId());
        if (saved.isPresent()) {
            return saved.get().getQuestions();
        }
        Resume resume = resumeService.findResumeOrPrimary(user, report.getResumeId())
                .orElseThrow(ResumeNotFoundException::new);
        List<String> blogTitles = blogService.findLatestPostTitles(report.getPosting().getCompany().getId(), 3);

        Optional<List<InterviewQuestionResponseDto>> written = interviewAiWriter.writeQuestions(report, resume, blogTitles, model);
        List<InterviewQuestionResponseDto> questions = written
                .orElseGet(() -> questionGenerator.generate(report, resume, blogTitles.stream().findFirst()));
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

    public GlobalResponse<List<InterviewQuestionResponseDto>> getQuestions(String email, Long reportId, String aiModel) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        User user = authService.getUserEntity(email);
        AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
        return GlobalResponse.ok(questionsOf(user, report, model));
    }

    public GlobalResponse<PracticeFeedbackResponseDto> submitAnswer(String email, Long reportId, String questionId,
                                                                    PracticeAnswerRequestDto practiceAnswerRequestDto, String aiModel) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        User user = authService.getUserEntity(email);
        AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
        InterviewQuestionResponseDto question = questionsOf(user, report, model).stream()
                .filter(item -> item.getId().equals(questionId))
                .findFirst()
                .orElseThrow(QuestionNotFoundException::new);
        String answer = practiceAnswerRequestDto.getAnswer();

        Optional<PracticeFeedbackResponseDto> graded = interviewAiWriter.grade(question, answer, model);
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
