package dev.hidly.javadda.interview.service;

import dev.hidly.javadda.interview.data.model.InterviewQuestionResponseDto;
import dev.hidly.javadda.interview.data.enums.InterviewerPersona;
import dev.hidly.javadda.interview.data.enums.QuestionCategory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InterviewerPersonaTest {
    private static InterviewQuestionResponseDto question(String id, QuestionCategory category, double probability) {
        return InterviewQuestionResponseDto.builder().id(id).question(id).category(category).probability(probability).answerPoints(List.of()).build();
    }

    @Test
    void 질문_아이디로_면접관을_알아요() {
        assertThat(InterviewerPersona.ofQuestionId("q-1")).isEqualTo(InterviewerPersona.BALANCED);
        assertThat(InterviewerPersona.ofQuestionId("q-p-0")).isEqualTo(InterviewerPersona.BALANCED);
        assertThat(InterviewerPersona.ofQuestionId("friendly-q-1")).isEqualTo(InterviewerPersona.FRIENDLY);
        assertThat(InterviewerPersona.ofQuestionId("strict-q-s-0")).isEqualTo(InterviewerPersona.STRICT);
        assertThat(InterviewerPersona.parse(null)).isEqualTo(InterviewerPersona.BALANCED);
        assertThat(InterviewerPersona.parse("strict")).isEqualTo(InterviewerPersona.STRICT);
    }

    @Test
    void 규칙_질문을_면접관에_맞춰_고르고_아이디를_바꿔요() {
        List<InterviewQuestionResponseDto> base = List.of(
                question("q-1", QuestionCategory.CULTURE, 0.9),
                question("q-2", QuestionCategory.CS, 0.5),
                question("q-3", QuestionCategory.TECH, 0.4),
                question("q-4", QuestionCategory.TECH, 0.8));

        List<InterviewQuestionResponseDto> strict = InterviewService.ruleQuestions(base, InterviewerPersona.STRICT);
        assertThat(strict).extracting(InterviewQuestionResponseDto::getId).containsExactly("strict-q-4", "strict-q-3", "strict-q-2");

        List<InterviewQuestionResponseDto> friendly = InterviewService.ruleQuestions(base, InterviewerPersona.FRIENDLY);
        assertThat(friendly.getFirst().getId()).isEqualTo("friendly-q-1");
        assertThat(friendly).allMatch(item -> InterviewerPersona.ofQuestionId(item.getId()) == InterviewerPersona.FRIENDLY);

        assertThat(InterviewService.ruleQuestions(base, InterviewerPersona.BALANCED)).isSameAs(base);
    }
}
