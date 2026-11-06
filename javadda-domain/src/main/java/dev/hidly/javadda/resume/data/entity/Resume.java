package dev.hidly.javadda.resume.data.entity;

import dev.hidly.javadda.common.jpa.StringListConverter;
import dev.hidly.javadda.resume.data.converter.ResumeProjectListConverter;
import dev.hidly.javadda.resume.data.converter.ResumeSkillListConverter;
import dev.hidly.javadda.resume.data.model.ResumeProjectDto;
import dev.hidly.javadda.resume.data.model.ResumeSkillDto;
import dev.hidly.javadda.resume.data.enums.ResumeSource;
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

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "resume")
public class Resume {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    private User user;

    /** 파일 이름이나 링크 */
    @Column(nullable = false, length = 500)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ResumeSource source;

    @Column(length = 1000)
    private String link;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    @Convert(converter = ResumeSkillListConverter.class)
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<ResumeSkillDto> skills = new ArrayList<>();

    /** 서류 검증과 예상 질문에 쓰는 문단 */
    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<String> paragraphs = new ArrayList<>();

    /** GitHub 레포로 만든 서류의 프로젝트 경험. 올린 서류(PDF, 링크)는 비어 있어요. */
    @Convert(converter = ResumeProjectListConverter.class)
    @Column(columnDefinition = "LONGTEXT")
    private List<ResumeProjectDto> projects;

    /** 서류를 읽은 AI 모델의 아이디. AI 없이 스킬 사전으로 읽었으면 rules예요. */
    @Column(length = 100)
    private String analyzedBy;

    /** 대표 이력서인지. 계정마다 하나만 대표예요. 적합도, 추천, 진단은 대표로 해요. */
    @Column(name = "is_primary", nullable = false)
    private boolean primary;
}
