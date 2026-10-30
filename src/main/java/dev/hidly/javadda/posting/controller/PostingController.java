package dev.hidly.javadda.posting.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.posting.data.dto.PostingResponseDto;
import dev.hidly.javadda.posting.service.PostingService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/postings")
@RequiredArgsConstructor
public class PostingController {
    private final PostingService postingService;

    @GetMapping
    @Operation(summary = "공고 목록 조회 (검색, 직군, 경력, 정렬)",
            description = "sort는 recent(기본), deadline, fit이에요. 로그인했고 대표 이력서가 있으면 fitScore가 채워져요.")
    public GlobalResponse<List<PostingResponseDto>> getPostings(@RequestParam(required = false) String query,
                                                                @RequestParam(required = false) String family,
                                                                @RequestParam(required = false) String career,
                                                                @RequestParam(required = false) String sort) {
        return postingService.getPostings(SecurityUtil.findUsername(), query, family, career, sort);
    }

    @GetMapping("/{id}")
    @Operation(summary = "공고 조회")
    public GlobalResponse<PostingResponseDto> getPosting(@PathVariable String id) {
        return postingService.getPosting(SecurityUtil.findUsername(), id);
    }
}
