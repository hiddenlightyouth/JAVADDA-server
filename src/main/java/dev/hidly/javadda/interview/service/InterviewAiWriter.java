package dev.hidly.javadda.interview.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.response.ApiEnum;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.common.text.PiiMasker;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.interview.data.dto.InterviewQuestionResponseDto;
import dev.hidly.javadda.interview.data.dto.PracticeFeedbackResponseDto;
import dev.hidly.javadda.interview.data.dto.QuestionSourceDto;
import dev.hidly.javadda.interview.data.enums.QuestionCategory;
import dev.hidly.javadda.interview.data.enums.QuestionSourceType;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.resume.data.entity.Resume;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** 예상 질문과 연습 채점을 AI로 해요. 쓸 수 없으면 빈 값이고, 부른 쪽이 규칙(QuestionGenerator, AnswerGrader)으로 해요. */
@Component
@RequiredArgsConstructor
public class InterviewAiWriter {
    /** AI에 보낼 서류 문단 수예요. 문단을 제목과 기간 줄에서 잘게 나눠서, 뒤쪽 내용(교육, 활동)이 빠지지 않게 넉넉히 둬요. */
    private static final int MAX_PARAGRAPHS = 12;
    private static final int MAX_QUESTIONS = 14;

    private final AiService aiService;

    record PostingInput(String company, String title, String family, String summary, List<String> required, List<String> preferred) {
    }

    record GapInput(String skill, String kind, String requirement, String evidence) {
    }

    /** avoidQuestions는 새로 뽑을 때 이미 나왔던 질문이에요. 처음 만들 때는 비어 있어요. */
    record QuestionsInput(PostingInput posting, List<String> paragraphs, List<GapInput> gaps, List<String> blogPosts, List<String> avoidQuestions) {
    }

    record AiQuestion(String question, String category, double probability, String sourceType, String sourceLabel,
                      String intent, List<String> answerPoints, String followUp) {
    }

    record AiQuestions(List<AiQuestion> questions) {
    }

    record AnswerInput(String question, String intent, List<String> answerPoints, String followUp, String answer) {
    }

    record AiAnswer(int score, List<String> good, List<String> improve, List<String> rephrase, String followUp, String modelAnswer) {
    }

    public Optional<List<InterviewQuestionResponseDto>> writeQuestions(AnalysisReport report, Resume resume, List<String> blogPosts,
                                                                      Optional<AiService.AiModel> model, Progress progress) {
        return writeQuestions(report, resume, blogPosts, List.of(), model, progress);
    }

    /** 이미 나왔던 질문(avoid)과 겹치지 않게 새로 만들어요. 예상 질문을 새로 뽑을 때 써요. */
    public Optional<List<InterviewQuestionResponseDto>> writeQuestions(AnalysisReport report, Resume resume, List<String> blogPosts,
                                                                      List<String> avoid, Optional<AiService.AiModel> model, Progress progress) {
        JobPosting posting = report.getPosting();
        QuestionsInput input = new QuestionsInput(
                new PostingInput(posting.getCompany().getName(), posting.getTitle(), posting.getFamily().getValue(), posting.getSummary(),
                        posting.getRequired(), posting.getPreferred()),
                resume.getParagraphs().stream().limit(MAX_PARAGRAPHS).map(PiiMasker::mask).toList(),
                report.getGaps().stream()
                        .map(gap -> new GapInput(gap.getSkill(), gap.getKind().getValue(), gap.getRequirement().getValue(),
                                gap.getEvidence() == null ? "" : gap.getEvidence()))
                        .toList(),
                blogPosts,
                avoid);

        // 질문 열 개 남짓에 질문마다 의도, 포인트, 꼬리 질문이 붙어요.
        return aiService.generate(model, "questions", input, AiQuestions.class, 8000, progress, 3600).flatMap(reply -> {
            List<AiQuestion> items = (reply.questions() == null ? List.<AiQuestion>of() : reply.questions()).stream()
                    .filter(item -> item != null && item.question() != null && !item.question().isBlank())
                    .sorted(Comparator.comparingDouble(AiQuestion::probability).reversed())
                    .limit(MAX_QUESTIONS)
                    .toList();
            if (items.isEmpty()) {
                return Optional.empty();
            }
            List<InterviewQuestionResponseDto> questions = new ArrayList<>();
            for (AiQuestion item : items) {
                questions.add(InterviewQuestionResponseDto.builder()
                        .id("q-" + (questions.size() + 1))
                        .question(item.question().strip())
                        .category(enumOr(QuestionCategory.class, item.category(), QuestionCategory.TECH))
                        .probability(Math.round(Math.clamp(item.probability(), 0, 1) * 100) / 100.0)
                        .source(QuestionSourceDto.builder()
                                .type(enumOr(QuestionSourceType.class, item.sourceType(), QuestionSourceType.CORPUS))
                                .label(item.sourceLabel() == null ? "" : item.sourceLabel().strip())
                                .build())
                        .intent(item.intent() == null ? "" : item.intent().strip())
                        .answerPoints(clean(item.answerPoints()))
                        .followUp(item.followUp() == null ? "" : item.followUp().strip())
                        .build());
            }
            return Optional.of(questions);
        });
    }

    public Optional<PracticeFeedbackResponseDto> grade(InterviewQuestionResponseDto question, String answer, Optional<AiService.AiModel> model,
                                                       Progress progress) {
        AnswerInput input = new AnswerInput(question.getQuestion(), question.getIntent(), question.getAnswerPoints(), question.getFollowUp(),
                PiiMasker.mask(answer));
        // 모범 답변이 더해져서 답이 길어졌어요(어림한 길이 900자에서 1500자).
        return aiService.generate(model, "answer", input, AiAnswer.class, 4000, progress, 1500).map(reply -> PracticeFeedbackResponseDto.builder()
                .score(Math.clamp(reply.score(), 0, 100))
                .good(clean(reply.good()))
                .improve(clean(reply.improve()))
                .rephrase(clean(reply.rephrase()))
                .followUp(reply.followUp() == null || reply.followUp().isBlank() ? question.getFollowUp() : reply.followUp().strip())
                .modelAnswer(reply.modelAnswer() == null ? "" : reply.modelAnswer().strip())
                .build());
    }

    private static <E extends Enum<E> & ApiEnum> E enumOr(Class<E> type, String value, E fallback) {
        try {
            return ApiEnum.from(type, value);
        } catch (InvalidParameterException e) {
            return fallback;
        }
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream().filter(Objects::nonNull).map(String::strip).filter(value -> !value.isEmpty()).toList();
    }
}
