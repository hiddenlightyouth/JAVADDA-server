package dev.hidly.javadda.report.data.dto;

import jakarta.validation.constraints.NotBlank;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 진단 요청이에요. resumeId가 없으면 대표 이력서로 진단해요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportRequestDto {
    @NotBlank
    private String postingId;

    private Long resumeId;
}
