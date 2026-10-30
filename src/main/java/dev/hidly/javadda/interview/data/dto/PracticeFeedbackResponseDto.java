package dev.hidly.javadda.interview.data.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 연습 답변의 점수와 피드백이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PracticeFeedbackResponseDto {
    private int score;
    private List<String> good;
    private List<String> improve;
    /** 이렇게 말해 보세요 */
    private List<String> rephrase;
    private String followUp;
}
