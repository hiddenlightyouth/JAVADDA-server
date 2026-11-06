package dev.hidly.javadda.report.data.model;

import dev.hidly.javadda.report.data.enums.ScoreKey;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 점수 구성 한 항목이에요. 필수 역량, 우대 역량, 프로젝트 근거, 요즘 뜨는 역량 네 개예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoreItemDto {
    private ScoreKey key;
    private int score;
    /** 전체 점수에서 차지하는 비중(0에서 1) */
    private double weight;
    private String note;
}
