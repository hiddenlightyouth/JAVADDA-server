package dev.hidly.javadda.progress.service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 같은 일(같은 리포트의 서류 검증 등)을 동시에 두 번 하지 않게 해요. 이미 하고 있으면 그 일이 끝나기를 기다려 같은 결과를 받고,
 * 기다리는 동안 그 일의 진행률을 기다리는 쪽의 진행률에도 보여줘요. 뒤에서 미리 만드는 일과 사용자의 요청이 겹칠 때 AI를 두 번 부르지 않아요.
 * 이 서버 안에서만 막아요. 서버가 여러 대면 겹칠 수 있고, 그때는 먼저 저장된 결과를 써요.
 */
public class SingleFlight<T> {
    private record Flight<T>(CompletableFuture<T> future, Progress progress) {
    }

    private final ConcurrentHashMap<String, Flight<T>> flights = new ConcurrentHashMap<>();

    public boolean isRunning(String key) {
        return flights.containsKey(key);
    }

    public T run(String key, Progress progress, Function<Progress, T> work) {
        Flight<T> mine = new Flight<>(new CompletableFuture<>(), progress);
        Flight<T> existing = flights.putIfAbsent(key, mine);
        if (existing != null) {
            existing.progress().mirrorTo(progress);
            try {
                return existing.future().join();
            } catch (CompletionException e) {
                if (e.getCause() instanceof RuntimeException cause) {
                    throw cause;
                }
                throw e;
            }
        }
        try {
            T result = work.apply(progress);
            mine.future().complete(result);
            return result;
        } catch (RuntimeException e) {
            mine.future().completeExceptionally(e);
            throw e;
        } finally {
            flights.remove(key, mine);
        }
    }
}
