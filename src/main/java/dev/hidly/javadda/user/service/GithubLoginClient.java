package dev.hidly.javadda.user.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * GitHub로 로그인할 때 GitHub를 불러요. 받은 코드를 토큰으로 바꾸고, 그 토큰으로 계정과 인증된 대표 이메일을 읽어요.
 * 토큰은 로그인에만 쓰고 저장하지 않아요.
 * OAuth App은 `github.login.*`이고, 비어 있으면 이력서 만들기의 GitHub 연결 App(`github.connect.*`)을 같이 써요.
 * 같이 쓰려면 그 App의 콜백 주소가 사이트 주소(https://javadda.hidly.dev)여야 /auth/github/callback도 받아요.
 */
@Slf4j
@Component
public class GithubLoginClient {
    private static final String API = "https://api.github.com";
    private static final String TOKEN_URL = "https://github.com/login/oauth/access_token";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final ObjectMapper objectMapper;
    private final String clientId;
    private final String clientSecret;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /** GitHub 계정이에요. email은 인증된 대표 이메일이고, 없으면 null이에요. */
    public record Identity(long id, String login, String name, String email) {}

    public GithubLoginClient(ObjectMapper objectMapper,
                             @Value("${github.login.client-id:}") String loginId,
                             @Value("${github.login.client-secret:}") String loginSecret,
                             @Value("${github.connect.client-id:}") String connectId,
                             @Value("${github.connect.client-secret:}") String connectSecret) {
        this.objectMapper = objectMapper;
        boolean own = !loginId.isBlank() && !loginSecret.isBlank();
        this.clientId = own ? loginId : connectId;
        this.clientSecret = own ? loginSecret : connectSecret;
    }

    public boolean enabled() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    public String clientId() {
        return clientId;
    }

    /** 코드로 GitHub 계정을 읽어요. 어디서든 실패하면 빈 값이에요. */
    public Optional<Identity> identify(String code, String redirectUri) {
        try {
            String form = Map.of("client_id", clientId, "client_secret", clientSecret, "code", code, "redirect_uri", redirectUri)
                    .entrySet().stream()
                    .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                    .collect(Collectors.joining("&"));
            JsonNode token = send(HttpRequest.newBuilder(URI.create(TOKEN_URL))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form)), null);
            String accessToken = token == null ? "" : token.path("access_token").asString("");
            if (accessToken.isBlank()) {
                log.warn("[identify] GitHub가 토큰을 주지 않음: {}", token == null ? "" : token.path("error").asString(""));
                return Optional.empty();
            }
            JsonNode user = send(HttpRequest.newBuilder(URI.create(API + "/user")).GET(), accessToken);
            if (user == null || user.path("id").asLong(0) <= 0) return Optional.empty();
            JsonNode emails = send(HttpRequest.newBuilder(URI.create(API + "/user/emails")).GET(), accessToken);
            String email = null;
            if (emails != null && emails.isArray()) {
                for (JsonNode item : emails) {
                    if (item.path("primary").asBoolean(false) && item.path("verified").asBoolean(false)) {
                        email = item.path("email").asString(null);
                    }
                }
            }
            String login = user.path("login").asString("");
            String name = user.path("name").asString("");
            return Optional.of(new Identity(user.path("id").asLong(), login, name.isBlank() ? login : name, email));
        } catch (IOException | RuntimeException e) {
            log.warn("[identify] GitHub 계정 조회 실패: {}", e.getMessage());
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    private JsonNode send(HttpRequest.Builder builder, String accessToken) throws IOException, InterruptedException {
        builder.timeout(TIMEOUT).header("Accept", accessToken == null ? "application/json" : "application/vnd.github+json")
                .header("User-Agent", "JAVADDA-server");
        if (accessToken != null) builder.header("Authorization", "Bearer " + accessToken).header("X-GitHub-Api-Version", "2022-11-28");
        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            log.warn("[send] GitHub 응답 {}: {}", response.statusCode(), builder.build().uri().getPath());
            return null;
        }
        return objectMapper.readTree(response.body());
    }
}
