package dev.hidly.javadda.report.data.model;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 스킬 하나의 최근 12주 공고 수예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillTrendDto {
    private String skill;
    private List<Integer> series;
}
