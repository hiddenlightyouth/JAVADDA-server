package dev.hidly.javadda.blog.controller;

import dev.hidly.javadda.blog.data.dto.BlogDigestResponseDto;
import dev.hidly.javadda.blog.data.dto.BlogOutlookResponseDto;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.common.response.GlobalResponse;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/blogs")
@RequiredArgsConstructor
public class BlogController {
    private final BlogService blogService;

    @GetMapping
    @Operation(summary = "기업 기술 블로그 요약 목록 조회")
    public GlobalResponse<List<BlogDigestResponseDto>> getBlogDigests() {
        return blogService.getBlogDigests();
    }

    @GetMapping("/outlook")
    @Operation(summary = "모든 기업 기술 블로그를 묶은 요즘 고민과 필요한 역량 총정리 조회")
    public GlobalResponse<BlogOutlookResponseDto> getOutlook() {
        return blogService.getOutlook();
    }
}
