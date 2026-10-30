package dev.hidly.javadda.blog.data.dto;

import dev.hidly.javadda.blog.data.entity.BlogPost;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlogPostResponseDto {
    private String id;
    private String title;
    private String url;
    /** 올린 날(YYYY-MM-DD) */
    private LocalDate date;
    private String summary;
    private List<String> themes;
    private List<String> skills;

    public static BlogPostResponseDto from(BlogPost post) {
        return BlogPostResponseDto.builder()
                .id(post.getId())
                .title(post.getTitle())
                .url(post.getUrl())
                .date(post.getPublishedOn())
                .summary(post.getSummary())
                .themes(post.getThemes())
                .skills(post.getSkills())
                .build();
    }
}
