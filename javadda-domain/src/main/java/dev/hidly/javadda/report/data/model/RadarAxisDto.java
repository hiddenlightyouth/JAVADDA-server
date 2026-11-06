package dev.hidly.javadda.report.data.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 레이더의 축 하나예요. 내 평균 숙련도와 공고가 이 축에 요구하는 수준(0에서 5)이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RadarAxisDto {
    private String axis;
    private double mine;
    private double required;
}
