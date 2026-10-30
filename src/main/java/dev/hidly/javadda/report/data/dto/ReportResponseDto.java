package dev.hidly.javadda.report.data.dto;

import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.data.enums.ReportStatus;
import dev.hidly.javadda.skill.data.dto.CourseResponseDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** 프론트엔드 `gap.ts`의 Report와 같은 모양이에요. pending이면 계산 값이 비어 있어요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportResponseDto {
    private Long id;
    private String postingId;
    private String companyId;
    private Long resumeId;
    private ReportStatus status;
    /** 글을 쓴 AI 모델. 규칙으로만 만들었으면 null이에요. */
    private String aiModel;
    private LocalDateTime createdAt;
    private int fitScore;
    private String summary;
    private List<ScoreItemDto> breakdown;
    private List<RadarAxisDto> radar;
    private List<SkillGapDto> gaps;
    private List<SkillTrendDto> trends;
    private List<RequirementCheckDto> checks;
    private List<CourseResponseDto> courses;
    private List<String> alternatives;

    public static ReportResponseDto from(AnalysisReport report) {
        return ReportResponseDto.builder()
                .id(report.getId())
                .postingId(report.getPosting().getId())
                .companyId(report.getPosting().getCompany().getId())
                .resumeId(report.getResumeId())
                .status(report.getStatus())
                .aiModel(report.getAiModel())
                .createdAt(report.getCreatedAt())
                .fitScore(report.getFitScore())
                .summary(report.getSummary() == null ? "" : report.getSummary())
                .breakdown(orEmpty(report.getBreakdown()))
                .radar(orEmpty(report.getRadar()))
                .gaps(orEmpty(report.getGaps()))
                .trends(orEmpty(report.getTrends()))
                .checks(orEmpty(report.getChecks()))
                .courses(orEmpty(report.getCourses()))
                .alternatives(orEmpty(report.getAlternatives()))
                .build();
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}
