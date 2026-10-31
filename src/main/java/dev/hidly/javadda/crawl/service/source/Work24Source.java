package dev.hidly.javadda.crawl.service.source;

import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import dev.hidly.javadda.crawl.service.CrawlException;
import dev.hidly.javadda.crawl.service.CrawlHttp;
import dev.hidly.javadda.crawl.service.FeedParser;
import dev.hidly.javadda.crawl.service.Work24Properties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 고용24 채용정보 Open API예요. 중소기업까지 여러 기업의 공고가 한곳에 모여 있어서 공고마다 기업이 달라요.
 * 낱말마다 최신 공고를 몇 쪽씩 읽어 합치고, 신입과 주니어가 지원할 수 없는 경력 공고는 AI에 보내기 전에 걸러요.
 * 본문 API의 응답 모양이 바뀌어도 되게 글자만 통째로 읽고, 읽지 못하면 목록의 내용으로 정리해요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Work24Source implements PostingSourceAdapter {
    private static final String LIST_API = "https://www.work24.go.kr/cm/openApi/call/wk/callOpenApiSvcInfo210L01.do";
    private static final String DETAIL_API = "https://www.work24.go.kr/cm/openApi/call/wk/callOpenApiSvcInfo210D01.do";
    private static final int PAGE_SIZE = 100;
    private static final int MAX_CAREER_MONTHS = 36;
    private static final Pattern MONTHS = Pattern.compile("(\\d{1,3})\\s*개월");
    private static final Pattern YEARS = Pattern.compile("(\\d{1,2})\\s*년");
    private static final Pattern DATE = Pattern.compile("(\\d{2,4})[-.](\\d{1,2})[-.](\\d{1,2})");

    private final CrawlHttp http;
    private final Work24Properties properties;

    @Override
    public CrawlKind kind() {
        return CrawlKind.WORK24;
    }

    @Override
    public List<RawPosting> list(CrawlSource source) {
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new CrawlException("WORK24_API_KEY가 없어요");
        }
        Map<String, RawPosting> postings = new LinkedHashMap<>();
        for (String keyword : properties.keywords()) {
            for (int page = 1; page <= properties.pages(); page++) {
                List<RawPosting> listed = parseList(http.getXml(listUrl(keyword, page)));
                listed.forEach(posting -> postings.putIfAbsent(posting.externalId(), posting));
                if (listed.size() < PAGE_SIZE) {
                    break;
                }
            }
        }
        return List.copyOf(postings.values());
    }

    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        try {
            String url = DETAIL_API + "?authKey=" + key() + "&callTp=D&returnType=XML&infoSvc=VALIDATION&wantedAuthNo="
                    + encode(posting.externalId());
            String text = parseDetail(http.getXml(url));
            return text.isBlank() ? posting.detail() : text + "\n" + posting.detail();
        } catch (CrawlException e) {
            log.info("[detail] 본문을 읽지 못해 목록 내용으로 정리해요: {} {}", posting.externalId(), e.getMessage());
            return posting.detail();
        }
    }

    private String listUrl(String keyword, int page) {
        return LIST_API + "?authKey=" + key() + "&callTp=L&returnType=XML&sortOrderBy=DESC&display=" + PAGE_SIZE
                + "&startPage=" + page + "&keyword=" + encode(keyword);
    }

    private String key() {
        return encode(properties.apiKey().strip());
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    static List<RawPosting> parseList(String xml) {
        Document document = read(xml);
        NodeList wanted = document.getElementsByTagName("wanted");
        java.util.ArrayList<RawPosting> postings = new java.util.ArrayList<>();
        for (int index = 0; index < wanted.getLength(); index++) {
            Element item = (Element) wanted.item(index);
            String id = text(item, "wantedAuthNo");
            String career = text(item, "career");
            if (id.isBlank() || tooSenior(career)) {
                continue;
            }
            String company = text(item, "company");
            if (company.isBlank()) {
                continue;
            }
            String industry = text(item, "indTpNm");
            String title = text(item, "title");
            String region = text(item, "region");
            String body = String.join("\n", "회사: " + company, "업종: " + industry, "채용 제목: " + title, "경력: " + career,
                    "학력: " + text(item, "minEdubg"), "근무지역: " + region, "근무형태: " + text(item, "holidayTpNm"));
            postings.add(new RawPosting(id, title, text(item, "wantedInfoUrl"), date(text(item, "regDt")),
                    date(text(item, "closeDt")), region, body,
                    new RawPosting.Employer(text(item, "busino"), company, industry)));
        }
        return postings;
    }

    /** 응답 안의 글자를 줄로 이어요. 어떤 항목이 오든 AI가 읽어서 정리해요. */
    static String parseDetail(String xml) {
        Document document = read(xml);
        StringBuilder text = new StringBuilder();
        collect(document.getDocumentElement(), text);
        return text.toString().strip();
    }

    private static void collect(Node node, StringBuilder text) {
        NodeList children = node.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node child = children.item(index);
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                collect(child, text);
            } else if (child.getNodeType() == Node.TEXT_NODE || child.getNodeType() == Node.CDATA_SECTION_NODE) {
                String value = child.getTextContent().strip();
                if (!value.isEmpty()) {
                    text.append(value).append('\n');
                }
            }
        }
    }

    /** 인증키가 틀리거나 서비스가 막히면 고용24는 200으로 error를 돌려줘요. */
    private static Document read(String xml) {
        Document document = FeedParser.document(xml);
        NodeList errors = document.getElementsByTagName("error");
        if (errors.getLength() > 0) {
            throw new CrawlException("고용24 오류: " + errors.item(0).getTextContent().strip());
        }
        return document;
    }

    private static String text(Element item, String tag) {
        NodeList nodes = item.getElementsByTagName(tag);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().strip();
    }

    /** 경력 기간을 적은 공고에서 최소 기간이 3년을 넘으면 서비스 대상이 아니에요. */
    static boolean tooSenior(String career) {
        if (career == null || career.isBlank() || career.contains("관계없음") || career.contains("신입")) {
            return false;
        }
        Matcher months = MONTHS.matcher(career);
        if (months.find()) {
            return Integer.parseInt(months.group(1)) > MAX_CAREER_MONTHS;
        }
        Matcher years = YEARS.matcher(career);
        return years.find() && Integer.parseInt(years.group(1)) * 12 > MAX_CAREER_MONTHS;
    }

    /** 25-11-30이나 2025-11-30 모양을 읽어요. "채용시까지"처럼 날짜가 없으면 null이에요. */
    static LocalDateTime date(String value) {
        Matcher matcher = DATE.matcher(value == null ? "" : value);
        if (!matcher.find()) {
            return null;
        }
        int year = Integer.parseInt(matcher.group(1));
        try {
            return LocalDate.of(year < 100 ? 2000 + year : year, Integer.parseInt(matcher.group(2)),
                    Integer.parseInt(matcher.group(3))).atTime(23, 59);
        } catch (java.time.DateTimeException e) {
            return null;
        }
    }
}
