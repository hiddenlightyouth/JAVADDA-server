package dev.hidly.javadda.github.service;

import dev.hidly.javadda.github.data.exception.GithubConnectFailedException;
import dev.hidly.javadda.github.data.exception.GithubNotConnectedException;
import dev.hidly.javadda.resume.data.exception.ExternalFetchFailedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 연결한 계정의 토큰으로 GitHub를 불러요. 우리가 만든 주소(github.com/login/oauth, api.github.com)로만 요청하고 리다이렉트는 따라가지 않아요.
 * 토큰이 막혔으면(사용자가 GitHub에서 권한을 거뒀으면) GithubNotConnectedException이에요.
 */
@Slf4j
@Component
public class GithubClient {
    private static final String API = "https://api.github.com";
    private static final String TOKEN_URL = "https://github.com/login/oauth/access_token";
    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final int MAX_BODY_BYTES = 3_000_000;

    private final ObjectMapper objectMapper;
    private final String clientId;
    private final String clientSecret;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public GithubClient(ObjectMapper objectMapper,
                        @Value("${github.connect.client-id:}") String clientId,
                        @Value("${github.connect.client-secret:}") String clientSecret) {
        this.objectMapper = objectMapper;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public record Token(String accessToken, String scopes) {
    }

    /** GitHub 연결을 켜 뒀는지예요. Client ID와 Secret이 둘 다 있어야 해요. */
    public boolean enabled() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    public String clientId() {
        return clientId;
    }

    /** 화면이 받아 온 인가 코드를 토큰으로 바꿔요. */
    public Token exchange(String code, String redirectUri) {
        if (!enabled()) {
            throw new GithubConnectFailedException();
        }
        String form = Map.of("client_id", clientId, "client_secret", clientSecret, "code", code, "redirect_uri", redirectUri)
                .entrySet().stream()
                .map(entry -> entry.getKey() + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        HttpResponse<InputStream> response = send(HttpRequest.newBuilder(URI.create(TOKEN_URL))
                .timeout(TIMEOUT)
                .header("Accept", "application/json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("User-Agent", "JAVADDA-server")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build());
        if (response.statusCode() / 100 != 2) {
            discard(response);
            log.warn("[exchange] GitHub 토큰 교환 실패: {}", response.statusCode());
            throw new GithubConnectFailedException();
        }
        JsonNode body = objectMapper.readTree(readBody(response));
        String token = body.path("access_token").asString("");
        if (token.isBlank()) {
            log.warn("[exchange] GitHub가 토큰을 주지 않음: {}", body.path("error").asString(""));
            throw new GithubConnectFailedException();
        }
        return new Token(token, body.path("scope").asString(""));
    }

    /** 연결을 끊을 때 GitHub에 준 권한도 거둬요. 실패해도 연결은 끊어요(사용자가 GitHub 설정에서 지울 수 있어요). */
    public void revoke(String token) {
        if (!enabled() || token == null) {
            return;
        }
        String basic = Base64.getEncoder().encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
        try {
            HttpResponse<InputStream> response = send(HttpRequest.newBuilder(URI.create(API + "/applications/" + clientId + "/grant"))
                    .timeout(TIMEOUT)
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Basic " + basic)
                    .header("User-Agent", "JAVADDA-server")
                    .method("DELETE", HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of("access_token", token))))
                    .build());
            discard(response);
        } catch (RuntimeException e) {
            log.warn("[revoke] GitHub 권한 거두기 실패: {}", e.getMessage());
        }
    }

    /** 404면 빈 값이에요(없는 레포, README). 204(빈 레포의 참여자)도 빈 값이에요. */
    public Optional<JsonNode> json(String token, String path) {
        return get(token, path, "application/vnd.github+json").map(body -> {
            try {
                return objectMapper.readTree(body);
            } catch (RuntimeException e) {
                throw new ExternalFetchFailedException();
            }
        });
    }

    public Optional<String> raw(String token, String path) {
        return get(token, path, "application/vnd.github.raw+json");
    }

    private Optional<String> get(String token, String path, String accept) {
        HttpResponse<InputStream> response = send(HttpRequest.newBuilder(URI.create(API + path))
                .timeout(TIMEOUT)
                .header("Accept", accept)
                .header("Authorization", "Bearer " + token)
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "JAVADDA-server")
                .GET()
                .build());
        int status = response.statusCode();
        if (status == 404 || status == 409 || status == 204) {
            discard(response);
            return Optional.empty();
        }
        if (status == 401) {
            discard(response);
            throw new GithubNotConnectedException();
        }
        if (status / 100 != 2) {
            discard(response);
            log.warn("[get] GitHub 응답 실패: {} {}", status, path);
            throw new ExternalFetchFailedException();
        }
        return Optional.of(readBody(response));
    }

    private HttpResponse<InputStream> send(HttpRequest request) {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException e) {
            log.warn("[send] GitHub 요청 실패: {}", e.getMessage());
            throw new ExternalFetchFailedException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ExternalFetchFailedException();
        }
    }

    private static void discard(HttpResponse<InputStream> response) {
        try {
            response.body().close();
        } catch (IOException ignored) {
            // 닫다가 난 오류는 응답을 버리는 데 영향이 없어요.
        }
    }

    private static String readBody(HttpResponse<InputStream> response) {
        try (InputStream body = response.body()) {
            return new String(body.readNBytes(MAX_BODY_BYTES), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ExternalFetchFailedException();
        }
    }
}
