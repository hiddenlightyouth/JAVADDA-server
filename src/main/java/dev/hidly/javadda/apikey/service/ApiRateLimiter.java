package dev.hidly.javadda.apikey.service;

import dev.hidly.javadda.apikey.data.entity.ApiKey;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 키마다 1분과 하루(한국 시각) 호출 수를 Redis에 세요. 넘으면 몇 초 뒤에 다시 부를 수 있는지 돌려줘요.
 * Redis에 닿지 못하면 막지 않고 넘겨요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApiRateLimiter {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private final RedisTemplate<String, Object> redis;

    /** usedToday는 이번 호출까지 센 오늘의 수, retryAfter는 막혔을 때 기다릴 초(막히지 않았으면 0)예요. */
    public record Result(long usedToday, long retryAfter) {
        public boolean limited() { return retryAfter > 0; }
    }

    public Result hit(ApiKey key) {
        try {
            long epochMinute = System.currentTimeMillis() / 60_000;
            LocalDate today = LocalDate.now(SEOUL);
            long minute = count("api:rate:" + key.getId() + ":m:" + epochMinute, Duration.ofMinutes(2));
            long day = count("api:rate:" + key.getId() + ":d:" + today, Duration.ofDays(2));
            if (day > key.getPerDay()) {
                long untilMidnight = Duration.between(LocalDateTime.now(SEOUL), today.plusDays(1).atStartOfDay()).toSeconds();
                return new Result(day, Math.max(1, untilMidnight));
            }
            if (minute > key.getPerMinute()) {
                return new Result(day, Math.max(1, 60 - (System.currentTimeMillis() / 1000) % 60));
            }
            return new Result(day, 0);
        } catch (RuntimeException e) {
            log.warn("[hit] 호출 수를 세지 못해 넘겨요: {}", e.getMessage());
            return new Result(0, 0);
        }
    }

    private long count(String key, Duration ttl) {
        Long value = redis.opsForValue().increment(key);
        if (value != null && value == 1) redis.expire(key, ttl);
        return value == null ? 0 : value;
    }
}
