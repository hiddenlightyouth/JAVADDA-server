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

/** 우아한형제들 채용 API예요. 개발 직군(BA005001) 목록을 읽고, 본문은 공고마다 recruitContents예요. */
@Component
@RequiredArgsConstructor
public class WoowaSource implements PostingSourceAdapter {
    private static final String API = "https://career.woowahan.com/w1/recruits";
    private static final String LIST = API + "?category=jobGroupCodes%3ABA005001&recruitCampaignSeq=0&jobGroupCodes=BA005001&size=50&sort=updateDate%2Cdesc&page=";
    private static final int MAX_PAGES = 4;

    private final CrawlHttp http;

    @Override
    public CrawlKind kind() {
        return CrawlKind.WOOWA;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        List<RawPosting> postings = new ArrayList<>();
        for (int page = 0; page < MAX_PAGES; page++) {
            JsonNode data = http.getJson(LIST + page).path("data");
            for (JsonNode job : data.path("list")) {
                String number = job.path("recruitNumber").asString("");
                postings.add(new RawPosting(
                        number,
                        job.path("recruitName").asString(""),
                        "https://career.woowahan.com/recruitment/" + number + "/detail",
                        CrawlDates.parse(job.path("recruitOpenDate").asString("")),
                        CrawlDates.parse(job.path("recruitEndDate").asString("")),
                        "서울 송파",
                        null));
            }
            if (page + 1 >= data.path("totalPageNumber").asInt(1)) {
                break;
            }
        }
        return postings;
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        if (!posting.externalId().matches("[A-Za-z0-9]{1,30}")) {
            return "";
        }
        return PageText.fromHtml(http.getJson(API + "/" + posting.externalId()).path("data").path("recruitContents").asString(""));
    }
}
