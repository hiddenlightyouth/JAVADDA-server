package dev.hidly.javadda.crawl.service.source;

import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import dev.hidly.javadda.crawl.service.CrawlHttp;
import dev.hidly.javadda.crawl.service.PageText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Greenhouse 보드(쿠팡, 당근)예요. target이 보드 이름이에요. 목록은 /jobs, 본문은 /jobs/{id}의 content예요.
 * Greenhouse가 주는 absolute_url이 회사 첫 화면으로 가는 보드는 공고 페이지 주소를 따로 만들어요(DETAIL_URLS).
 */
@Component
@RequiredArgsConstructor
public class GreenhouseSource implements PostingSourceAdapter {
    private static final String API = "https://boards-api.greenhouse.io/v1/boards/";
    /** 보드 이름과 공고 페이지 주소 틀이에요. %s에 공고 아이디가 들어가요. */
    private static final Map<String, String> DETAIL_URLS = Map.of(
            "daangn", "https://careers.daangn.com/jobs/role/%s/");

    private final CrawlHttp http;

    @Override
    public CrawlKind kind() {
        return CrawlKind.GREENHOUSE;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        JsonNode jobs = http.getJson(API + board(source) + "/jobs").path("jobs");
        List<RawPosting> postings = new ArrayList<>();
        for (JsonNode job : jobs) {
            String published = job.path("first_published").asString(job.path("updated_at").asString(""));
            postings.add(new RawPosting(
                    job.path("id").asString(""),
                    job.path("title").asString(""),
                    urlOf(board(source), job),
                    CrawlDates.parse(published),
                    null,
                    job.path("location").path("name").asString(""),
                    null));
        }
        return postings;
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        JsonNode job = http.getJson(API + board(source) + "/jobs/" + posting.externalId());
        return PageText.fromHtml(job.path("content").asString(""));
    }

    static String urlOf(String board, JsonNode job) {
        String template = DETAIL_URLS.get(board);
        String id = job.path("id").asString("");
        return template != null && id.matches("\\d{1,20}") ? template.formatted(id) : job.path("absolute_url").asString("");
    }

    private static String board(CrawlSource source) {
        String board = source.getTarget() == null ? "" : source.getTarget().strip();
        if (!board.matches("[A-Za-z0-9_-]{1,60}")) {
            throw new IllegalArgumentException("Greenhouse 보드 이름이 올바르지 않아요: " + board);
        }
        return board;
    }
}
