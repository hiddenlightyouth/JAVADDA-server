package dev.hidly.javadda.interview.data.dto;

import dev.hidly.javadda.interview.data.model.PracticeFeedbackResponseDto;

import dev.hidly.javadda.interview.data.entity.LabPracticeAnswer;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 저장해 둔 실험실 기술 면접 답변 하나예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabAnswerResponseDto {
    private Long id;
    private String questionId;
    private String question;
    private String topic;
    private String interviewer;
    private String answer;
    private PracticeFeedbackResponseDto feedback;
    private LocalDateTime createdAt;

    public static LabAnswerResponseDto from(LabPracticeAnswer answer) {
        return LabAnswerResponseDto.builder()
                .id(answer.getId())
                .questionId(answer.getQuestionId())
                .question(answer.getQuestion())
                .topic(answer.getTopic())
                .interviewer(answer.getInterviewer())
                .answer(answer.getAnswer())
                .feedback(answer.getFeedback())
                .createdAt(answer.getCreatedAt())
                .build();
    }
}
