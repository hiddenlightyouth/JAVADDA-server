package dev.hidly.javadda.openapi.controller;

import dev.hidly.javadda.apikey.data.enums.ApiScope;
import dev.hidly.javadda.apikey.web.RequireScope;
import dev.hidly.javadda.blog.data.dto.BlogDigestResponseDto;
import dev.hidly.javadda.blog.data.dto.BlogOutlookResponseDto;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.openapi.dto.PublicDtos.*;
import dev.hidly.javadda.openapi.service.PublicApiService;
import dev.hidly.javadda.openapi.service.PublicContestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

import java.util.List;

/**
 * 승인된 API 키로 부르는 공개 API예요. 요청 헤더 `X-API-Key`에 키를 넣어요.
 * 메서드마다 `@RequireScope`의 권한이 키에 있어야 하고, 키마다 1분과 하루 호출 한도가 있어요.
 */
@Tag(name = "Public API", description = "승인된 API 키로 부르는 잡아따 공개 API")
@RestController
@RequestMapping("/api/public/v1")
@RequiredArgsConstructor
public class PublicApiController {
    private final PublicApiService service;
    private final BlogService blogs;
    private final PublicContestService contests;

    @GetMapping("/postings")
    @RequireScope(ApiScope.POSTINGS)
    @Operation(summary = "열린 채용 공고 검색. sort는 recent(기본)나 deadline, size는 100까지")
    public GlobalResponse<Page<Posting>> postings(@RequestParam(required = false) String query, @RequestParam(required = false) String family,
                                                  @RequestParam(required = false) String career, @RequestParam(required = false) String company,
                                                  @RequestParam(required = false) String sort, @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return GlobalResponse.ok(service.postings(query, family, career, company, sort, page, size));
    }

    @GetMapping("/postings/{id}")
    @RequireScope(ApiScope.POSTINGS)
    @Operation(summary = "공고 하나. 마감된 공고는 closedAt이 있어요")
    public GlobalResponse<Posting> posting(@PathVariable String id) { return GlobalResponse.ok(service.posting(id)); }

    @GetMapping("/companies")
    @RequireScope(ApiScope.COMPANIES)
    @Operation(summary = "기업 목록. category로 사업 분류를 걸러요")
    public GlobalResponse<Page<Company>> companies(@RequestParam(required = false) String query, @RequestParam(required = false) String category,
                                                   @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return GlobalResponse.ok(service.companies(query, category, page, size));
    }

    @GetMapping("/companies/{id}")
    @RequireScope(ApiScope.COMPANIES)
    @Operation(summary = "기업 하나")
    public GlobalResponse<Company> company(@PathVariable String id) { return GlobalResponse.ok(service.company(id)); }

    @GetMapping("/skills")
    @RequireScope(ApiScope.SKILLS)
    @Operation(summary = "스킬 사전. axis(언어, 프레임워크, 데이터베이스, 인프라, 협업, CS 기초)로 걸러요")
    public GlobalResponse<List<Skill>> skills(@RequestParam(required = false) String axis) { return GlobalResponse.ok(service.skills(axis)); }

    @GetMapping("/skills/{name}")
    @RequireScope(ApiScope.SKILLS)
    @Operation(summary = "스킬 하나와 추천 강의. 별칭(스프링, k8s)으로도 찾아요")
    public GlobalResponse<Skill> skill(@PathVariable String name) { return GlobalResponse.ok(service.skill(name)); }

    @GetMapping("/stats/postings")
    @RequireScope(ApiScope.STATS)
    @Operation(summary = "열린 공고 통계(직군, 경력, 분류, 기업, 많이 찾는 역량)")
    public GlobalResponse<Stats> stats() { return GlobalResponse.ok(service.stats()); }

    @GetMapping("/blogs")
    @RequireScope(ApiScope.BLOGS)
    @Operation(summary = "기업 기술 블로그 요약")
    public GlobalResponse<List<BlogDigestResponseDto>> blogs() { return blogs.getBlogDigests(); }

    @GetMapping("/blogs/outlook")
    @RequireScope(ApiScope.BLOGS)
    @Operation(summary = "여러 기업 기술 블로그의 총정리")
    public GlobalResponse<BlogOutlookResponseDto> outlook() { return blogs.getOutlook(); }

    @GetMapping("/contests")
    @RequireScope(ApiScope.CONTESTS)
    @Operation(summary = "마감하지 않은 공모전 전체. status는 all(기본), open, upcoming, sort는 deadline(기본)이나 recent")
    public GlobalResponse<Page<Contest>> contests(@RequestParam(required = false) String query, @RequestParam(required = false) String category,
                                                  @RequestParam(required = false) String status, @RequestParam(required = false) String sort,
                                                  @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return GlobalResponse.ok(contests.contests(query, category, status, sort, page, size));
    }

    @GetMapping("/contests/open")
    @RequireScope(ApiScope.CONTESTS)
    @Operation(summary = "지금 접수할 수 있는 공모전")
    public GlobalResponse<Page<Contest>> openContests(@RequestParam(required = false) String query, @RequestParam(required = false) String category,
                                                      @RequestParam(required = false) String sort, @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        return GlobalResponse.ok(contests.open(query, category, sort, page, size));
    }

    @GetMapping("/contests/upcoming")
    @RequireScope(ApiScope.CONTESTS)
    @Operation(summary = "접수를 아직 시작하지 않은 공모전. 접수 시작이 가까운 순서")
    public GlobalResponse<Page<Contest>> upcomingContests(@RequestParam(required = false) String query, @RequestParam(required = false) String category,
                                                          @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return GlobalResponse.ok(contests.upcoming(query, category, page, size));
    }

    @GetMapping("/contests/closing")
    @RequireScope(ApiScope.CONTESTS)
    @Operation(summary = "오늘부터 days일 안에 마감하는 공모전. days는 0(오늘 마감)부터 90까지, 기본 7")
    public GlobalResponse<Page<Contest>> closingContests(@RequestParam(defaultValue = "7") int days, @RequestParam(required = false) String query,
                                                         @RequestParam(required = false) String category, @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        return GlobalResponse.ok(contests.closing(days, query, category, page, size));
    }

    @GetMapping("/contests/new")
    @RequireScope(ApiScope.CONTESTS)
    @Operation(summary = "그날 새로 올라온 공모전. date나 from과 to(31일까지), 주지 않으면 오늘")
    public GlobalResponse<Page<Contest>> newContests(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                     @RequestParam(required = false) String category, @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return GlobalResponse.ok(contests.added(date, from, to, category, page, size));
    }

    @GetMapping("/contests/categories")
    @RequireScope(ApiScope.CONTESTS)
    @Operation(summary = "분야마다 마감하지 않은 공모전 수와 접수 중인 수")
    public GlobalResponse<List<ContestCategoryCount>> contestCategories() { return GlobalResponse.ok(contests.categories()); }

    @GetMapping("/contests/{id}")
    @RequireScope(ApiScope.CONTESTS)
    @Operation(summary = "공모전 하나. 마감한 공모전도 서버가 지우기 전(마감 뒤 7일)까지 있어요")
    public GlobalResponse<Contest> contest(@PathVariable String id) { return GlobalResponse.ok(contests.contest(id)); }
}
