package dev.hidly.javadda.ai.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * AI 공급자에 JSON을 보내고 답을 스트림(SSE)으로 받아요. 받은 이벤트의 data(JSON)를 하나씩 넘겨요.
 * 이벤트를 하나도 받기 전에 429, 5xx, 연결 오류가 나면 한 번 더 보내요. 전체 시간이 timeout을 넘으면 끊어요.
 */
final class AiHttp {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private static final ScheduledExecutorService WATCHDOG = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ai-stream-watchdog");
        thread.setDaemon(true);
        return thread;
    });

    private AiHttp() {
    }

    static void stream(String url, Map<String, String> headers, String body, Duration timeout, ObjectMapper objectMapper,
                       Consumer<JsonNode> onEvent) {
        AiCallException last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            AtomicBoolean received = new AtomicBoolean(false);
            try {
                streamOnce(url, headers, body, timeout, objectMapper, event -> {
                    received.set(true);
                    onEvent.accept(event);
                });
                return;
            } catch (AiCallException e) {
                last = e;
                if (!e.isRetryable() || received.get()) {
                    throw e;
                }
                sleep(1500L * (attempt + 1));
            }
        }
        throw last;
    }

    private static void streamOnce(String url, Map<String, String> headers, String body, Duration timeout, ObjectMapper objectMapper,
                                   Consumer<JsonNode> onEvent) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        headers.forEach(request::header);
        HttpResponse<Stream<String>> response;
        try {
            response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofLines());
        } catch (IOException e) {
            throw new AiCallException(e.getClass().getSimpleName() + " " + e.getMessage(), true);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiCallException("interrupted", false);
        }

        try (Stream<String> lines = response.body()) {
            int status = response.statusCode();
            if (status / 100 != 2) {
                String detail = String.join(" ", lines.limit(20).toList());
                throw new AiCallException("HTTP " + status + " " + detail.substring(0, Math.min(300, detail.length())),
                        status == 429 || status >= 500);
            }
            AtomicBoolean timedOut = new AtomicBoolean(false);
            ScheduledFuture<?> watchdog = WATCHDOG.schedule(() -> {
                timedOut.set(true);
                lines.close();
            }, timeout.toMillis(), TimeUnit.MILLISECONDS);
            try {
                StringBuilder data = new StringBuilder();
                Iterator<String> iterator = lines.iterator();
                while (iterator.hasNext()) {
                    String line = iterator.next();
                    if (line.isEmpty()) {
                        dispatch(data, objectMapper, onEvent);
                    } else if (line.startsWith("data:")) {
                        if (!data.isEmpty()) {
                            data.append('\n');
                        }
                        data.append(line.substring(5).stripLeading());
                    }
                }
                dispatch(data, objectMapper, onEvent);
            } catch (UncheckedIOException | IllegalStateException e) {
                throw new AiCallException(timedOut.get() ? "timeout" : "stream " + e.getMessage(), !timedOut.get());
            } finally {
                watchdog.cancel(false);
            }
            if (timedOut.get()) {
                throw new AiCallException("timeout", false);
            }
        }
    }

    private static void dispatch(StringBuilder data, ObjectMapper objectMapper, Consumer<JsonNode> onEvent) {
        if (data.isEmpty()) {
            return;
        }
        String text = data.toString();
        data.setLength(0);
        if (!text.startsWith("{")) {
            return;
        }
        onEvent.accept(objectMapper.readTree(text));
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
