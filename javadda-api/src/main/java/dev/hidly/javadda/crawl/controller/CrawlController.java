package dev.hidly.javadda.crawl.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.crawl.admin.CrawlAdminService;
import dev.hidly.javadda.crawl.data.dto.CrawlSourceResponseDto;
import dev.hidly.javadda.crawl.signal.CrawlTarget;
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
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/crawl")
@RequiredArgsConstructor
public class CrawlController {
    private final CrawlAdminService crawlAdminService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "공고와 기술 블로그, 공모전 바로 모으기 (관리자, target은 all, postings, blogs, contests). 배치 앱이 몇 초 안에 시작해요")
    public GlobalResponse<Void> start(@RequestParam(defaultValue = "all") String target) {
        CrawlTarget value = switch (target.toLowerCase()) {
            case "all" -> CrawlTarget.ALL;
            case "postings" -> CrawlTarget.POSTINGS;
            case "blogs" -> CrawlTarget.BLOGS;
            case "contests" -> CrawlTarget.CONTESTS;
            default -> throw new InvalidParameterException();
        };
        return crawlAdminService.start(value);
    }

    @GetMapping("/status")
    @Operation(summary = "모으기가 돌고 있는지 (관리자, 배치가 아직 집어 가지 않은 요청도 돌고 있는 것으로 봐요)")
    public GlobalResponse<Map<String, Boolean>> status() {
        return crawlAdminService.status();
    }

    @GetMapping("/sources")
    @Operation(summary = "모으는 곳과 마지막 결과 조회 (관리자)")
    public GlobalResponse<List<CrawlSourceResponseDto>> getSources() {
        return crawlAdminService.getSources();
    }
}
