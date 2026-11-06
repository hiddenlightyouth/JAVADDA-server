package dev.hidly.javadda.interview.data.dto;

import dev.hidly.javadda.interview.data.model.PracticeFeedbackResponseDto;

import dev.hidly.javadda.interview.data.entity.PracticeAnswer;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 저장해 둔 연습 답변 하나예요. 무엇을 물었고, 내가 뭐라고 답했고, 어떤 피드백을 받았는지 담아요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PracticeAnswerResponseDto {
    private Long id;
    private String questionId;
    /** 답할 때의 질문 글이에요. 질문을 찾을 수 없으면 빈 글이에요. */
    private String question;
    private String answer;
    private PracticeFeedbackResponseDto feedback;
    private LocalDateTime createdAt;

    public static PracticeAnswerResponseDto of(PracticeAnswer answer, String question) {
        return PracticeAnswerResponseDto.builder()
                .id(answer.getId())
                .questionId(answer.getQuestionId())
                .question(question)
                .answer(answer.getAnswer())
                .feedback(answer.getFeedback())
                .createdAt(answer.getCreatedAt())
                .build();
    }
}
