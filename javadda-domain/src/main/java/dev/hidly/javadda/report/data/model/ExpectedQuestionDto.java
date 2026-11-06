package dev.hidly.javadda.report.data.model;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 갭에서 나올 만한 질문과 답변 포인트예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExpectedQuestionDto {
    private String question;
    private List<String> points;
}
