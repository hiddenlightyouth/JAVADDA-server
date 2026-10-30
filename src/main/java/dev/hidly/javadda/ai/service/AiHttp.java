package dev.hidly.javadda.ai.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

/** AI 공급자에 JSON을 보내요. 429와 5xx는 한 번 더 보내요. */
final class AiHttp {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private AiHttp() {
    }

    static String post(String url, Map<String, String> headers, String body, Duration timeout) {
        AiCallException last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                return postOnce(url, headers, body, timeout);
            } catch (AiCallException e) {
                last = e;
                if (!e.isRetryable()) {
                    throw e;
                }
                sleep(1500L * (attempt + 1));
            }
        }
        throw last;
    }

    private static String postOnce(String url, Map<String, String> headers, String body, Duration timeout) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        headers.forEach(request::header);
        try {
            HttpResponse<String> response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status / 100 == 2) {
                return response.body();
            }
            String detail = response.body() == null ? "" : response.body();
            throw new AiCallException("HTTP " + status + " " + detail.substring(0, Math.min(300, detail.length())),
                    status == 429 || status >= 500);
        } catch (IOException e) {
            throw new AiCallException(e.getClass().getSimpleName() + " " + e.getMessage(), true);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiCallException("interrupted", false);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
