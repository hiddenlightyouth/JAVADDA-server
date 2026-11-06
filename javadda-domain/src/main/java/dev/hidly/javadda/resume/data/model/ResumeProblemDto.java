package dev.hidly.javadda.resume.data.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 프로젝트에서 겪은 문제 해결 경험 하나예요. 원인과 판단은 없으면 빈 글자예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProblemDto {
    private String title;
    private String problem;
    private String cause;
    private String solution;
    private String effect;
    private String decision;
}
