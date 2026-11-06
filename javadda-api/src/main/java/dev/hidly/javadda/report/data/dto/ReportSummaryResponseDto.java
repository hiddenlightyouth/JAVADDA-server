package dev.hidly.javadda.report.data.dto;

import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.data.enums.ReportStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 사이드바의 내 리포트 한 줄이에요. 기업 이름, 공고 제목, 적합도, 때를 담아요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportSummaryResponseDto {
    private Long id;
    private String postingId;
    private String postingTitle;
    private String companyId;
    private String companyName;
    private Long resumeId;
    private ReportStatus status;
    private int fitScore;
    private LocalDateTime createdAt;

    public static ReportSummaryResponseDto from(AnalysisReport report) {
        return ReportSummaryResponseDto.builder()
                .id(report.getId())
                .postingId(report.getPosting().getId())
                .postingTitle(report.getPosting().getTitle())
                .companyId(report.getPosting().getCompany().getId())
                .companyName(report.getPosting().getCompany().getName())
                .resumeId(report.getResumeId())
                .status(report.getStatus())
                .fitScore(report.getFitScore())
                .createdAt(report.getCreatedAt())
                .build();
    }
}
