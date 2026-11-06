package dev.hidly.javadda.interview.data.model;

import dev.hidly.javadda.interview.data.enums.QuestionSourceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 질문이 어디서 나왔는지예요. 서류 문단, 갭, 강점, 기술 블로그, 기출이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionSourceDto {
    private QuestionSourceType type;
    private String label;
}
