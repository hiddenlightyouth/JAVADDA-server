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

/** 라인 채용 사이트(Gatsby)의 page-data예요. LINE Plus의 Engineering 공고만 쓰고, 본문은 공고마다 page-data에서 읽어요. */
@Component
@RequiredArgsConstructor
public class LineSource implements PostingSourceAdapter {
    private static final String BASE = "https://careers.linecorp.com";

    private final CrawlHttp http;

    @Override
    public CrawlKind kind() {
        return CrawlKind.LINE;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        JsonNode edges = http.getJson(BASE + "/page-data/ko/jobs/page-data.json").path("result").path("data").path("allStrapiJobs").path("edges");
        List<RawPosting> postings = new ArrayList<>();
        for (JsonNode edge : edges) {
            JsonNode job = edge.path("node");
            if (!has(job.path("companies"), "LINE Plus") || !has(job.path("job_unit"), "Engineering")) {
                continue;
            }
            String id = job.path("strapiId").asString("");
            JsonNode city = job.path("cities").path(0);
            postings.add(new RawPosting(
                    id,
                    job.path("title").asString(""),
                    BASE + "/ko/jobs/" + id,
                    CrawlDates.parse(job.path("start_date").asString("")),
                    CrawlDates.parse(job.path("end_date").asString("")),
                    city.path("name").asString(""),
                    null));
        }
        return postings;
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        if (!posting.externalId().matches("\\d{1,10}")) {
            return "";
        }
        List<String> strings = new ArrayList<>();
        PageText.collect(http.getJson(BASE + "/page-data/ko/jobs/" + posting.externalId() + "/page-data.json")
                .path("result").path("data"), strings);
        return String.join("\n", strings);
    }

    private static boolean has(JsonNode items, String name) {
        for (JsonNode item : items) {
            if (item.path("name").asString("").equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }
}
