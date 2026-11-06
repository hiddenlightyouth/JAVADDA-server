package dev.hidly.javadda.crawl.signal;

import dev.hidly.javadda.crawl.data.exception.CrawlRunningException;
import dev.hidly.javadda.infra.redis.RedisService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * API와 배치가 Redis로 모으기를 주고받아요. 둘은 다른 프로세스라서 메모리의 값을 함께 볼 수 없어요.
 * <ul>
 *   <li>API는 관리자가 누른 모으기를 {@code crawl:request}에 남겨요. 이미 돌고 있거나 남겨 둔 요청이 있으면 409예요.</li>
 *   <li>배치는 몇 초마다 요청을 읽어 지우고(한 번만 읽혀요) 돌려요.</li>
 *   <li>배치는 도는 동안 {@code crawl:running}을 잡아 두고 짧게 다시 늘려요. 배치가 죽으면 잠시 뒤 저절로 풀려요.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class CrawlSignal {
    static final String REQUEST_KEY = "crawl:request";
    static final String RUNNING_KEY = "crawl:running";
    /** 배치가 꺼져 있으면 요청은 이만큼 기다리다 사라져요. */
    static final Duration REQUEST_TTL = Duration.ofMinutes(10);
    /** 배치가 이 안에 다시 늘리지 않으면 잠금이 풀려요. */
    public static final Duration RUNNING_TTL = Duration.ofMinutes(2);

    private final RedisService redisService;

    /** 관리자의 모으기 요청을 남겨요. 이미 돌고 있거나 기다리는 요청이 있으면 409예요. */
    public void request(CrawlTarget target) {
        if (redisService.hasKey(RUNNING_KEY) || !redisService.setIfAbsent(REQUEST_KEY, target.name(), REQUEST_TTL)) {
            throw new CrawlRunningException();
        }
    }

    /** 돌고 있거나 배치가 아직 집어 가지 않은 요청이 있으면 true예요. */
    public boolean isBusy() {
        return redisService.hasKey(RUNNING_KEY) || redisService.hasKey(REQUEST_KEY);
    }

    /** 배치가 남겨 둔 요청을 읽고 지워요. 읽지 못한 값이면 버려요. */
    public Optional<CrawlTarget> takeRequest() {
        Object value = redisService.getAndDelete(REQUEST_KEY);
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(CrawlTarget.valueOf(value.toString()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** 배치가 모으기를 시작할 때 잡아요. 다른 배치가 잡고 있으면 false예요. */
    public boolean acquire(String owner) {
        return redisService.setIfAbsent(RUNNING_KEY, owner, RUNNING_TTL);
    }

    /** 도는 동안 잠금을 다시 늘려요. */
    public void extend() {
        redisService.expire(RUNNING_KEY, RUNNING_TTL);
    }

    public void release() {
        redisService.deleteValues(RUNNING_KEY);
    }
}
