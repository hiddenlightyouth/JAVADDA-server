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

/** 토스 채용 API예요. 직무 묶음마다 대표 공고(primary_job)가 있고, 본문은 공고 페이지에서 읽어요. */
@Component
@RequiredArgsConstructor
public class TossSource implements PostingSourceAdapter {
    private static final String LIST = "https://api-public.toss.im/api/v3/ipd-eggnog/career/job-groups";

    private final CrawlHttp http;

    @Override
    public CrawlKind kind() {
        return CrawlKind.TOSS;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        List<RawPosting> postings = new ArrayList<>();
        for (JsonNode group : http.getJson(LIST).path("success")) {
            JsonNode job = group.path("primary_job");
            if (job.isMissingNode() || job.isNull()) {
                continue;
            }
            postings.add(new RawPosting(
                    job.path("id").asString(""),
                    job.path("title").asString(group.path("title").asString("")),
                    job.path("absolute_url").asString(""),
                    CrawlDates.parse(job.path("first_published").asString("")),
                    CrawlDates.parse(job.path("application_deadline").asString("")),
                    job.path("location").path("name").asString(""),
                    null));
        }
        return postings;
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        return PageText.fromPage(http.getHtml(posting.url()), http.objectMapper());
    }
}
