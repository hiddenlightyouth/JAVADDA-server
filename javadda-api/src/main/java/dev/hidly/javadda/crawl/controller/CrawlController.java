package dev.hidly.javadda.crawl.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.crawl.data.dto.CrawlSourceResponseDto;
import dev.hidly.javadda.crawl.service.CrawlService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/crawl")
@RequiredArgsConstructor
public class CrawlController {
    private final CrawlService crawlService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "공고와 기술 블로그, 공모전 바로 모으기 (관리자, target은 all, postings, blogs, contests)")
    public GlobalResponse<Void> start(@RequestParam(defaultValue = "all") String target) {
        CrawlService.Target value = switch (target.toLowerCase()) {
            case "all" -> CrawlService.Target.ALL;
            case "postings" -> CrawlService.Target.POSTINGS;
            case "blogs" -> CrawlService.Target.BLOGS;
            case "contests" -> CrawlService.Target.CONTESTS;
            default -> throw new InvalidParameterException();
        };
        return crawlService.start(value);
    }

    @GetMapping("/status")
    public GlobalResponse<java.util.Map<String, Boolean>> status() {
        return GlobalResponse.ok(java.util.Map.of("running", crawlService.isRunning()));
    }

    @GetMapping("/sources")
    @Operation(summary = "모으는 곳과 마지막 결과 조회 (관리자)")
    public GlobalResponse<List<CrawlSourceResponseDto>> getSources() {
        return crawlService.getSources();
    }
}
