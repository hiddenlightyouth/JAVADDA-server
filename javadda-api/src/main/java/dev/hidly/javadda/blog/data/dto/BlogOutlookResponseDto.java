package dev.hidly.javadda.blog.data.dto;

import dev.hidly.javadda.blog.data.model.OutlookSkillDto;
import dev.hidly.javadda.blog.data.model.OutlookThemeDto;

import dev.hidly.javadda.blog.data.entity.BlogOutlook;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** 프론트엔드 `blogs.ts`의 BlogOutlook과 같은 모양이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlogOutlookResponseDto {
    private String headline;
    private String summary;
    private List<OutlookThemeDto> themes;
    private List<OutlookSkillDto> skills;
    private LocalDateTime generatedAt;

    public static BlogOutlookResponseDto from(BlogOutlook outlook) {
        return BlogOutlookResponseDto.builder()
                .headline(outlook.getHeadline())
                .summary(outlook.getSummary())
                .themes(outlook.getThemes())
                .skills(outlook.getSkills())
                .generatedAt(outlook.getGeneratedAt())
                .build();
    }
}
