package dev.hidly.javadda.interview.data.model;

import dev.hidly.javadda.interview.data.enums.QuestionCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 프론트엔드 `gap.ts`의 InterviewQuestion과 같은 모양이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewQuestionResponseDto {
    private String id;
    private String question;
    private QuestionCategory category;
    /** 나올 확률(0에서 1) */
    private double probability;
    private QuestionSourceDto source;
    private String intent;
    private List<String> answerPoints;
    private String followUp;
}
