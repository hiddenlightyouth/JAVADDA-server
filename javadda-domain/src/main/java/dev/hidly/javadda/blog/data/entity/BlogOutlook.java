package dev.hidly.javadda.blog.data.entity;

import dev.hidly.javadda.blog.data.converter.OutlookSkillListConverter;
import dev.hidly.javadda.blog.data.converter.OutlookThemeListConverter;
import dev.hidly.javadda.blog.data.model.OutlookSkillDto;
import dev.hidly.javadda.blog.data.model.OutlookThemeDto;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 모든 기업 기술 블로그를 묶어 본 총정리예요. 줄은 하나(id 1)만 두고, 블로그를 모을 때 AI가 새로 써서 덮어써요.
 * 요즘 기업들이 무엇을 고민하는지와, 그 흐름을 따라가려면 필요한 역량을 담아요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "blog_outlook")
public class BlogOutlook {
    public static final long SINGLE_ID = 1L;

    @Id
    private Long id;

    /** 요즘 기업들이 가장 많이 고민하는 것 한 문장 */
    @Column(nullable = false, length = 500)
    private String headline;

    /** 전체 흐름과 앞으로의 예측 한 문단 */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Convert(converter = OutlookThemeListConverter.class)
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<OutlookThemeDto> themes = new ArrayList<>();

    @Convert(converter = OutlookSkillListConverter.class)
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<OutlookSkillDto> skills = new ArrayList<>();

    /** AI가 쓴 때 */
    @Column(nullable = false)
    private LocalDateTime generatedAt;
}
