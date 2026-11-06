package dev.hidly.javadda.resume.data.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** GitHub 프로젝트 포트폴리오의 항목 하나예요. content는 항목 제목 없는 마크다운 본문이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumePortfolioSectionDto {
    /** intro, period, team, stack, role, features, trouble, result */
    private String key;
    private String title;
    private String content;
}
