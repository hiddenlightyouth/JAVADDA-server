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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 고용24 Open API예요. 여러 기업의 공고가 한곳에 모여 있어서 공고마다 기업이 달라요.
 * 일반 채용정보(210L01)는 기업회원 키만 받아서, 개인회원 키면 공채속보(210L21)를 읽어요. 키를 바꾸면 저절로 일반 채용정보로 넘어가요.
 * 일반 채용정보: 낱말마다 최신 공고를 몇 쪽씩 읽어 합치고, 신입과 주니어가 지원할 수 없는 경력 공고는 AI에 보내기 전에 걸러요.
 * 본문 API의 응답 모양이 바뀌어도 되게 글자만 통째로 읽고, 읽지 못하면 목록의 내용으로 정리해요.
 * 공채속보: 중견기업과 공공기관 공고가 전부 오고 제목이 "하반기 채용"처럼 뭉뚱그려져서, 상세의 직종과 모집 직무로 개발 공고를 골라요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Work24Source implements PostingSourceAdapter {
    private static final String LIST_API = "https://www.work24.go.kr/cm/openApi/call/wk/callOpenApiSvcInfo210L01.do";
    private static final String DETAIL_API = "https://www.work24.go.kr/cm/openApi/call/wk/callOpenApiSvcInfo210D01.do";
    private static final String OPEN_LIST_API = "https://www.work24.go.kr/cm/openApi/call/wk/callOpenApiSvcInfo210L21.do";
    private static final String OPEN_DETAIL_API = "https://www.work24.go.kr/cm/openApi/call/wk/callOpenApiSvcInfo210D21.do";
    /** 공채속보 공고의 아이디 앞머리예요. 일반 채용정보와 겹치지 않게, 상세 API를 고르게 붙여요. */
    private static final String OPEN_PREFIX = "open-";
    private static final String PERSONAL_KEY_ERROR = "개인회원";
    /** 공채속보를 끝까지 읽는 쪽 수 한도예요. 전체가 400건 안쪽이라 넉넉해요. */
    private static final int OPEN_MAX_PAGES = 20;
    private static final Pattern DEV_JOB = Pattern.compile("(?i)소프트웨어|데이터|정보보안|정보보호");
    private static final Pattern DEV_ROLE = Pattern.compile(
            "(?i)소프트웨어|\\bSW\\b|\\bIT\\b|\\bAI\\b|전산|개발자|백엔드|프론트엔드|서버 ?개발|웹 ?개발|앱 ?개발|데이터|디지털|정보화|정보보안|정보보호|클라우드|DevOps");
    private static final Pattern PACKED_DATE = Pattern.compile("^(\\d{4})(\\d{2})(\\d{2})$");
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
        try {
            return listWanted();
        } catch (CrawlException e) {
            if (e.getMessage() == null || !e.getMessage().contains(PERSONAL_KEY_ERROR)) {
                throw e;
            }
            log.info("[list] 개인회원 키라 공채속보를 읽어요");
            return listOpenRecruitment();
        }
    }

    /** 공채속보는 제목으로 고를 수 없어서 상세까지 읽어 봐요. 일반 채용정보는 제목으로 골라요. */
    @Override
    public boolean candidate(RawPosting posting) {
        return posting.externalId().startsWith(OPEN_PREFIX) || PostingSourceAdapter.super.candidate(posting);
    }

    private List<RawPosting> listWanted() {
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

    private List<RawPosting> listOpenRecruitment() {
        List<RawPosting> postings = new ArrayList<>();
        for (int page = 1; page <= OPEN_MAX_PAGES; page++) {
            List<RawPosting> listed = parseOpenList(http.getXml(OPEN_LIST_API + "?authKey=" + key()
                    + "&callTp=L&returnType=XML&display=" + PAGE_SIZE + "&startPage=" + page));
            postings.addAll(listed);
            if (listed.size() < PAGE_SIZE) {
                break;
            }
        }
        return postings;
    }

    /** 공채속보에서 개발 직무가 없는 공고면 빈 글자를 돌려줘요. */
    @Override
    public String detail(CrawlSource source, RawPosting posting) {
        if (posting.externalId().startsWith(OPEN_PREFIX)) {
            String seqno = posting.externalId().substring(OPEN_PREFIX.length());
            return parseOpenDetail(http.getXml(OPEN_DETAIL_API + "?authKey=" + key() + "&callTp=D&returnType=XML&empSeqno=" + encode(seqno)));
        }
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
        List<RawPosting> postings = new ArrayList<>();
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

    static List<RawPosting> parseOpenList(String xml) {
        Document document = read(xml);
        NodeList items = document.getElementsByTagName("dhsOpenEmpInfo");
        List<RawPosting> postings = new ArrayList<>();
        for (int index = 0; index < items.getLength(); index++) {
            Element item = (Element) items.item(index);
            String id = text(item, "empSeqno");
            String company = text(item, "empBusiNm");
            String url = text(item, "empWantedHomepgDetail");
            if (id.isBlank() || company.isBlank()) {
                continue;
            }
            postings.add(new RawPosting(OPEN_PREFIX + id, text(item, "empWantedTitle"), url, date(text(item, "empWantedStdt")),
                    date(text(item, "empWantedEndt")), "", null, new RawPosting.Employer(null, company, text(item, "coClcdNm"))));
        }
        return postings;
    }

    /** 공고의 직종이나 모집 직무가 개발이면 상세의 글자를, 아니면 빈 글자를 돌려줘요. */
    static String parseOpenDetail(String xml) {
        Document document = read(xml);
        boolean dev = matches(document, "jobsCdKorNm", DEV_JOB) || matches(document, "empRecrNm", DEV_ROLE);
        return dev ? parseDetail(xml) : "";
    }

    private static boolean matches(Document document, String tag, Pattern pattern) {
        NodeList nodes = document.getElementsByTagName(tag);
        for (int index = 0; index < nodes.getLength(); index++) {
            if (pattern.matcher(nodes.item(index).getTextContent()).find()) {
                return true;
            }
        }
        return false;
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

    /** 25-11-30, 2025-11-30, 20251130 모양을 읽어요. "채용시까지"처럼 날짜가 없으면 null이에요. */
    static LocalDateTime date(String value) {
        String text = value == null ? "" : value.strip();
        Matcher packed = PACKED_DATE.matcher(text);
        Matcher matcher = packed.matches() ? packed : DATE.matcher(text);
        if (matcher == packed ? false : !matcher.find()) {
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
