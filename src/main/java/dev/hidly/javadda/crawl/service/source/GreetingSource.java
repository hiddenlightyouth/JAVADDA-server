package dev.hidly.javadda.crawl.service.source;

import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import dev.hidly.javadda.crawl.service.CrawlException;
import dev.hidly.javadda.crawl.service.CrawlHttp;
import dev.hidly.javadda.crawl.service.PageText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 그리팅(GreetingHR) 채용 페이지예요(무신사, 직방). target이 하위 도메인이에요.
 * 목록은 첫 페이지의 __NEXT_DATA__ 안 openings 쿼리에 있고, 본문은 공고 페이지에서 읽어요.
 */
@Component
@RequiredArgsConstructor
public class GreetingSource implements PostingSourceAdapter {
    private static final Pattern NEXT_DATA = Pattern.compile("(?is)<script[^>]+id=\"__NEXT_DATA__\"[^>]*>(.*?)</script>");

    private final CrawlHttp http;

    @Override
    public CrawlKind kind() {
        return CrawlKind.GREETING;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        String base = base(source);
        Matcher matcher = NEXT_DATA.matcher(http.getHtml(base + "/ko"));
        if (!matcher.find()) {
            throw new CrawlException("그리팅 페이지에서 공고 자료를 찾지 못했어요: " + base);
        }
        JsonNode queries = http.objectMapper().readTree(matcher.group(1)).path("props").path("pageProps").path("dehydratedState").path("queries");
        List<RawPosting> postings = new ArrayList<>();
        for (JsonNode query : queries) {
            if (!query.path("queryKey").path(0).asString("").equals("openings")) {
                continue;
            }
            for (JsonNode opening : query.path("state").path("data")) {
                String id = opening.path("openingId").asString("");
                postings.add(new RawPosting(
                        id,
                        opening.path("title").asString(""),
                        base + "/ko/o/" + id,
                        CrawlDates.parse(opening.path("openDate").asString("")),
                        CrawlDates.parse(opening.path("dueDate").asString("")),
                        "",
                        null));
            }
        }
        return postings;
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        return PageText.fromPage(http.getHtml(posting.url()), http.objectMapper());
    }

    private static String base(CrawlSource source) {
        String sub = source.getTarget() == null ? "" : source.getTarget().strip();
        if (!sub.matches("[a-z0-9-]{1,40}")) {
            throw new IllegalArgumentException("그리팅 하위 도메인이 올바르지 않아요: " + sub);
        }
        return "https://" + sub + ".career.greetinghr.com";
    }
}
