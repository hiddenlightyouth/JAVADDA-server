package dev.hidly.javadda.blog.data.dto;

import dev.hidly.javadda.blog.data.model.BlogConcernDto;

import dev.hidly.javadda.blog.data.entity.BlogDigest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 프론트엔드 `blogs.ts`의 BlogDigest와 같은 모양이에요. 주제 흐름(themeTrends)은 화면이 글에서 계산해요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlogDigestResponseDto {
    private String companyId;
    private String blog;
    private String platform;
    private String headline;
    private String analysis;
    private List<BlogConcernDto> concerns;
    private List<String> interview;
    /** 최신 글부터 */
    private List<BlogPostResponseDto> posts;

    public static BlogDigestResponseDto from(BlogDigest digest) {
        return BlogDigestResponseDto.builder()
                .companyId(digest.getCompanyId())
                .blog(digest.getBlog())
                .platform(digest.getPlatform())
                .headline(digest.getHeadline())
                .analysis(digest.getAnalysis())
                .concerns(digest.getConcerns())
                .interview(digest.getInterview())
                .posts(digest.getPosts().stream().map(BlogPostResponseDto::from).toList())
                .build();
    }
}
