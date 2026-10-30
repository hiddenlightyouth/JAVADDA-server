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

/** Greenhouse 보드(쿠팡, 당근)예요. target이 보드 이름이에요. 목록은 /jobs, 본문은 /jobs/{id}의 content예요. */
@Component
@RequiredArgsConstructor
public class GreenhouseSource implements PostingSourceAdapter {
    private static final String API = "https://boards-api.greenhouse.io/v1/boards/";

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
                    job.path("absolute_url").asString(""),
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

    private static String board(CrawlSource source) {
        String board = source.getTarget() == null ? "" : source.getTarget().strip();
        if (!board.matches("[A-Za-z0-9_-]{1,60}")) {
            throw new IllegalArgumentException("Greenhouse 보드 이름이 올바르지 않아요: " + board);
        }
        return board;
    }
}
