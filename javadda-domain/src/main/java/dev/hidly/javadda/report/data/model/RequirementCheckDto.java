package dev.hidly.javadda.report.data.model;

import dev.hidly.javadda.report.data.enums.CheckStatus;
import dev.hidly.javadda.report.data.enums.Requirement;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 필수와 우대 역량 점검 한 줄이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequirementCheckDto {
    private String skill;
    private Requirement requirement;
    private CheckStatus status;
}
