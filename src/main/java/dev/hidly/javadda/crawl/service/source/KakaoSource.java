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

/** 카카오 채용 API예요. 테크 직군 목록에 소개, 업무, 자격 요건이 같이 와서 본문을 따로 읽지 않아요. */
@Component
@RequiredArgsConstructor
public class KakaoSource implements PostingSourceAdapter {
    private static final String LIST = "https://careers.kakao.com/public/api/job-list?part=TECHNOLOGY&company=KAKAO&page=";
    private static final int MAX_PAGES = 5;

    private final CrawlHttp http;

    @Override
    public CrawlKind kind() {
        return CrawlKind.KAKAO;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        List<RawPosting> postings = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode body = http.getJson(LIST + page);
            for (JsonNode job : body.path("jobList")) {
                if (job.path("closeFlag").asBoolean(false)) {
                    continue;
                }
                String realId = job.path("realId").asString("");
                String detail = String.join("\n",
                        PageText.fromHtml(job.path("introduction").asString("")),
                        PageText.fromHtml(job.path("workContentDesc").asString("")),
                        PageText.fromHtml(job.path("qualification").asString("")));
                postings.add(new RawPosting(
                        realId,
                        job.path("jobOfferTitle").asString(""),
                        "https://careers.kakao.com/jobs/" + realId,
                        CrawlDates.parse(job.path("regDate").asString("")),
                        CrawlDates.parse(job.path("endDate").asString("")),
                        job.path("locationName").asString(""),
                        detail));
            }
            if (page >= body.path("totalPage").asInt(1)) {
                break;
            }
        }
        return postings;
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        return posting.detail();
    }
}
