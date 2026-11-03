package dev.hidly.javadda.crawl.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/**
 * 채용 페이지와 블로그 피드를 받아요. https만 받고, 정해 둔 도메인(ALLOWED_HOSTS)과 그 하위 도메인으로만 요청해요.
 * 외부 API가 돌려준 상세 주소도 이 검사를 거쳐서, 엉뚱한 곳(내부망)으로 요청하지 않아요.
 */
@Slf4j
@Component
public class CrawlHttp {
    private static final int MAX_BYTES = 12_000_000;
    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final String USER_AGENT = "Mozilla/5.0 (compatible; JAVADDA-crawler/1.0)";
    private static final Set<String> ALLOWED_HOSTS = Set.of(
            "boards-api.greenhouse.io", "api-public.toss.im", "toss.im", "toss.tech",
            "careers.kakao.com", "tech.kakao.com", "career.woowahan.com", "techblog.woowahan.com",
            "recruit.navercorp.com", "d2.naver.com", "careers.linecorp.com", "techblog.lycorp.co.jp",
            "career.greetinghr.com", "musinsacareers.com", "medium.com", "techblog.musinsa.com", "work24.go.kr", "opendata.alio.go.kr", "apis.data.go.kr", "careers.yanolja.co",
            "api.linkareer.com", "api2.campuspick.com", "wevity.com", "thinkcontest.com");

    private final ObjectMapper objectMapper;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public CrawlHttp(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 오류 기록과 로그에 인증키가 남지 않게 가려요. 오류는 관리자 화면에도 보여요. */
    static String masked(String url) {
        return url == null ? "" : url.replaceAll("(?i)(authKey=|serviceKey=)[^&]*", "$1***");
    }

    public static boolean allowed(String url) {
        try {
            URI uri = URI.create(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                return false;
            }
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            return ALLOWED_HOSTS.stream().anyMatch(allowed -> host.equals(allowed) || host.endsWith("." + allowed));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public String get(String url, String accept) {
        return send(HttpRequest.newBuilder(uriOf(url))
                .header("Accept", accept)
                .GET(), url);
    }

    /** 조건을 주소에 담고 POST로 부르는 API(공공기관 채용정보)를 불러요. 본문은 비어 있어도 JSON 형식이어야 받아 줘요. */
    public JsonNode postJson(String url) {
        String body = send(HttpRequest.newBuilder(uriOf(url))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}")), url);
        return json(body, url);
    }

    /** 본문을 담아 POST로 부르는 목록 API(공모전 사이트)를 불러요. contentType은 JSON이나 폼이에요. */
    public String post(String url, String contentType, String body, String accept) {
        return send(HttpRequest.newBuilder(uriOf(url))
                .header("Accept", accept)
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body)), url);
    }

    private static URI uriOf(String url) {
        if (!allowed(url)) {
            throw new CrawlException("허용하지 않은 주소: " + masked(url));
        }
        return URI.create(url);
    }

    private String send(HttpRequest.Builder builder, String url) {
        HttpRequest request = builder.timeout(TIMEOUT).header("User-Agent", USER_AGENT).build();
        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                byte[] bytes = body.readNBytes(MAX_BYTES);
                if (response.statusCode() / 100 != 2) {
                    throw new CrawlException("HTTP " + response.statusCode() + " " + masked(url));
                }
                // 리다이렉트를 따라간 뒤에도 허용한 도메인이어야 해요.
                if (!allowed(response.uri().toString())) {
                    throw new CrawlException("허용하지 않은 곳으로 리다이렉트: " + masked(response.uri().toString()));
                }
                return new String(bytes, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new CrawlException(e.getClass().getSimpleName() + " " + masked(url));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CrawlException("interrupted");
        }
    }

    public JsonNode getJson(String url) {
        return json(get(url, "application/json"), url);
    }

    private JsonNode json(String body, String url) {
        try {
            return objectMapper.readTree(body);
        } catch (RuntimeException e) {
            throw new CrawlException("JSON이 아니에요: " + masked(url));
        }
    }

    public String getXml(String url) {
        return get(url, "application/xml,text/xml");
    }

    public String getHtml(String url) {
        return get(url, "text/html,application/xhtml+xml");
    }

    public ObjectMapper objectMapper() {
        return objectMapper;
    }
}
