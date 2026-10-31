package dev.hidly.javadda.crawl.service.source;

import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import dev.hidly.javadda.crawl.service.AlioProperties;
import dev.hidly.javadda.crawl.service.CrawlException;
import dev.hidly.javadda.crawl.service.CrawlHttp;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 재정경제부 공공기관 채용정보 조회서비스(청년 일자리 올인원, opendata.alio.go.kr)예요. 조건을 주소에 담아 POST로 불러요. 진행 중인 공공기관 공고를 읽고, NCS 분류가 정보통신이거나 제목이 개발 직무인 공고만 골라요.
 * 기업은 이름으로 가려내서 고용24 공채속보로 들어온 같은 기관과 하나로 모여요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlioSource implements PostingSourceAdapter {
    private static final String API = "https://opendata.alio.go.kr/new/v1/recruit";
    /** 공공데이터포털의 같은 자료예요. 공고는 똑같아서 섞지 않고, 위 주소가 실패할 때만 불러요. */
    private static final String DATA_GO_KR_API = "https://apis.data.go.kr/1051000/recruitment";
    private static final String FALLBACK_URL = "https://job.alio.go.kr/recruit.do";
    private static final int PAGE_SIZE = 100;
    private static final int MAX_PAGES = 20;
    private static final Pattern DEV_NCS = Pattern.compile("정보통신");
    private static final Pattern DEV_TITLE = Pattern.compile("(?i)전산|\\bIT\\b|\\bICT\\b|정보화|정보보안|정보보호|데이터|디지털|소프트웨어|\\bAI\\b|개발자");

    private final CrawlHttp http;
    private final AlioProperties properties;

    @Override
    public CrawlKind kind() {
        return CrawlKind.ALIO;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        if (blank(properties.apiKey()) && blank(properties.dataGoKrApiKey())) {
            throw new CrawlException("ALIO_API_KEY가 없어요");
        }
        List<RawPosting> postings = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            List<RawPosting> listed = parseList(call("list", "resultType=json&ongoingYn=Y&numOfRows=" + PAGE_SIZE + "&pageNo=" + page));
            postings.addAll(listed);
            if (listed.size() < PAGE_SIZE) {
                break;
            }
        }
        return postings;
    }

    /** 목록의 NCS 분류와 제목으로 골라요. 공공기관 공고는 제목이 개발자라고 적히지 않아서 기본 제목 필터를 쓰지 않아요. */
    @Override
    public boolean candidate(RawPosting posting) {
        return DEV_NCS.matcher(posting.detail()).find() || DEV_TITLE.matcher(posting.title()).find();
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        try {
            JsonNode body = call("detail", "resultType=json&sn=" + encode(posting.externalId()));
            StringBuilder text = new StringBuilder();
            collect(body.path("result"), text);
            return text.isEmpty() ? posting.detail() : text + "\n" + posting.detail();
        } catch (CrawlException e) {
            return posting.detail();
        }
    }

    static List<RawPosting> parseList(JsonNode body) {
        String code = body.path("resultCode").asString("200");
        if (!code.equals("200") && !code.equals("00")) {
            throw new CrawlException("공공기관 채용정보 오류: " + code + " " + body.path("resultMsg").asString(""));
        }
        List<RawPosting> postings = new ArrayList<>();
        for (JsonNode item : body.path("result")) {
            String id = item.path("recrutPblntSn").asString("");
            String institution = item.path("instNm").asString("").strip();
            if (id.isBlank() || institution.isBlank()) {
                continue;
            }
            String title = item.path("recrutPbancTtl").asString("");
            String region = item.path("workRgnNmLst").asString("");
            String text = String.join("\n", "기관: " + institution, "채용 제목: " + title, "채용구분: " + item.path("recrutSeNm").asString(""),
                    "고용형태: " + item.path("hireTypeNmLst").asString(""), "NCS: " + item.path("ncsCdNmLst").asString(""),
                    "근무지역: " + region, "응시자격: " + item.path("aplyQlfcCn").asString(""));
            postings.add(new RawPosting(id, title, urlOf(item.path("srcUrl").asString("")), Work24Source.date(item.path("pbancBgngYmd").asString("")),
                    Work24Source.date(item.path("pbancEndYmd").asString("")), region, text,
                    new RawPosting.Employer(null, institution, "공공기관")));
        }
        return postings;
    }

    /** 원문 주소가 "해당없음"처럼 주소가 아니면 공공기관 채용정보 목록으로 보내요. */
    static String urlOf(String url) {
        String value = url == null ? "" : url.strip();
        return value.startsWith("http://") || value.startsWith("https://") ? value : FALLBACK_URL;
    }

    private static void collect(JsonNode node, StringBuilder text) {
        if (node.isString()) {
            String value = node.asString().strip();
            if (!value.isEmpty()) {
                text.append(value).append('\n');
            }
            return;
        }
        for (JsonNode child : node) {
            collect(child, text);
        }
    }

    /** 청년 일자리 올인원을 먼저 부르고, 실패하거나 키가 없으면 공공데이터포털을 불러요. */
    private JsonNode call(String operation, String query) {
        if (blank(properties.apiKey())) {
            return fromDataGoKr(operation, query);
        }
        try {
            return http.postJson(API + "/" + operation + ".do?serviceKey=" + key(properties.apiKey()) + "&" + query);
        } catch (CrawlException e) {
            if (blank(properties.dataGoKrApiKey())) {
                throw e;
            }
            log.warn("[call] 공공데이터포털로 다시 불러요: {}", e.getMessage());
            return fromDataGoKr(operation, query);
        }
    }

    private JsonNode fromDataGoKr(String operation, String query) {
        return http.getJson(DATA_GO_KR_API + "/" + operation + "?serviceKey=" + key(properties.dataGoKrApiKey()) + "&" + query);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    /** 인코딩된 키를 넣어도 두 번 인코딩하지 않아요. */
    private static String key(String value) {
        String key = value.strip();
        return key.contains("%") ? key : encode(key);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
