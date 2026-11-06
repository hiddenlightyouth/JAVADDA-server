package dev.hidly.javadda.interview.data.model;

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
    /** 이렇게 답했으면 좋았어요. 지원자의 답을 바탕으로 빠진 포인트를 채운 모범 답변이에요. 이 값을 더하기 전에 저장한 답변은 null이에요. */
    private String modelAnswer;
}
