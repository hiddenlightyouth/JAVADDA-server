package dev.hidly.javadda.report.data.entity;

import dev.hidly.javadda.common.jpa.StringListConverter;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.report.data.converter.CourseListConverter;
import dev.hidly.javadda.report.data.converter.RadarAxisListConverter;
import dev.hidly.javadda.report.data.converter.RequirementCheckListConverter;
import dev.hidly.javadda.report.data.converter.ScoreItemListConverter;
import dev.hidly.javadda.report.data.converter.SkillGapListConverter;
import dev.hidly.javadda.report.data.converter.SkillTrendListConverter;
import dev.hidly.javadda.report.data.model.RadarAxisDto;
import dev.hidly.javadda.report.data.model.RequirementCheckDto;
import dev.hidly.javadda.report.data.model.ScoreItemDto;
import dev.hidly.javadda.report.data.model.SkillGapDto;
import dev.hidly.javadda.report.data.model.SkillTrendDto;
import dev.hidly.javadda.report.data.enums.ReportStatus;
import dev.hidly.javadda.skill.data.model.CourseResponseDto;
import dev.hidly.javadda.user.data.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 진단 리포트예요. 만들기 시작하면 pending으로 저장하고, 뒤에서 계산을 마치면 done으로 바꿔요.
 * 갭, 점수 구성 같은 값은 통째로 읽고 쓰는 값이라 JSON 컬럼에 둬요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "analysis_report")
public class AnalysisReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "posting_id", nullable = false)
    @ToString.Exclude
    private JobPosting posting;

    /** 진단한 서류의 아이디. 서류를 지워도 리포트는 남아서 외래 키로 묶지 않아요. */
    @Column(nullable = false)
    private Long resumeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status;

    /** 글을 쓴 AI 모델의 아이디. AI 없이 규칙으로만 만들었으면 비어 있어요. */
    @Column(length = 100)
    private String aiModel;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private int fitScore;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Convert(converter = ScoreItemListConverter.class)
    @Column(columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<ScoreItemDto> breakdown = new ArrayList<>();

    @Convert(converter = RadarAxisListConverter.class)
    @Column(columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<RadarAxisDto> radar = new ArrayList<>();

    @Convert(converter = SkillGapListConverter.class)
    @Column(columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<SkillGapDto> gaps = new ArrayList<>();

    @Convert(converter = SkillTrendListConverter.class)
    @Column(columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<SkillTrendDto> trends = new ArrayList<>();

    @Convert(converter = RequirementCheckListConverter.class)
    @Column(columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<RequirementCheckDto> checks = new ArrayList<>();

    @Convert(converter = CourseListConverter.class)
    @Column(columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<CourseResponseDto> courses = new ArrayList<>();

    /** 더 잘 맞는 다른 공고의 아이디 */
    @Convert(converter = StringListConverter.class)
    @Column(columnDefinition = "TEXT")
    @Builder.Default
    private List<String> alternatives = new ArrayList<>();
}
