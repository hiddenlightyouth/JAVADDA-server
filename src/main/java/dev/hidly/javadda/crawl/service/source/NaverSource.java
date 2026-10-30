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

/** 네이버 채용 목록이에요. 10개씩 나눠 오고, Tech 분류만 써요. 본문은 공고 페이지(서버가 그린 HTML)에서 읽어요. */
@Component
@RequiredArgsConstructor
public class NaverSource implements PostingSourceAdapter {
    private static final String LIST = "https://recruit.navercorp.com/rcrt/loadJobList.do?firstIndex=";
    private static final int MAX_PAGES = 15;

    private final CrawlHttp http;

    @Override
    public CrawlKind kind() {
        return CrawlKind.NAVER;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        List<RawPosting> postings = new ArrayList<>();
        for (int page = 0; page < MAX_PAGES; page++) {
            JsonNode body = http.getJson(LIST + page * 10);
            JsonNode list = body.path("list");
            if (!list.isArray() || list.isEmpty()) {
                break;
            }
            for (JsonNode job : list) {
                if (!job.path("classCdNm").asString("").equalsIgnoreCase("Tech")) {
                    continue;
                }
                String id = job.path("annoId").asString("");
                postings.add(new RawPosting(
                        id,
                        job.path("annoSubject").asString(""),
                        "https://recruit.navercorp.com/rcrt/view.do?annoId=" + id,
                        CrawlDates.parse(job.path("staYmdTime").asString("")),
                        CrawlDates.parse(job.path("endYmdTime").asString("")),
                        "경기 분당",
                        null));
            }
            if ((page + 1) * 10 >= body.path("totalSize").asInt(0)) {
                break;
            }
        }
        return postings;
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        return PageText.fromPage(http.getHtml(posting.url()), http.objectMapper());
    }
}
