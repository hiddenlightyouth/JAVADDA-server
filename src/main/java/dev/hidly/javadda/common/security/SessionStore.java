package dev.hidly.javadda.common.security;

import dev.hidly.javadda.common.redis.RedisService;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 로그인한 기기(세션)를 Redis에 둬요. 로그인할 때마다 세션 아이디(sid)를 새로 만들어 토큰에 넣고, 기기마다 따로 Refresh Token을 가져요.
 * 키는 `session:세션아이디`(세션 하나의 JSON)와 `sessions:이메일`(그 계정의 세션 아이디 모음)이고, 둘 다 Refresh Token이 끝나는 때까지 둬요.
 * 세션을 지우면 그 기기의 토큰은 다음 요청부터 막혀요(`JwtTokenProvider.validateToken`).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionStore {
    private static final String SESSION_PREFIX = "session:";
    private static final String USER_PREFIX = "sessions:";

    private final RedisService redisService;
    private final ObjectMapper objectMapper;

    /** 세션 하나예요. refreshToken은 이 기기에 마지막으로 내준 것이고, 재발급할 때 이 값과 맞아야 해요. */
    @Builder(toBuilder = true)
    public record Session(String sid, String email, String deviceName, String userAgent, String ipAddress,
                          LocalDateTime createdAt, LocalDateTime lastUsedAt, String refreshToken) {
    }

    public void save(Session session, Duration ttl) {
        redisService.setValues(SESSION_PREFIX + session.sid(), objectMapper.writeValueAsString(session), ttl);
        String userKey = USER_PREFIX + session.email();
        redisService.addToSet(userKey, session.sid());
        redisService.expire(userKey, ttl);
    }

    public Optional<Session> find(String sid) {
        Object value = redisService.getValues(SESSION_PREFIX + sid);
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value.toString(), Session.class));
        } catch (RuntimeException e) {
            log.warn("[find] 세션을 읽지 못함: {}", sid);
            return Optional.empty();
        }
    }

    public boolean exists(String sid) {
        return redisService.hasKey(SESSION_PREFIX + sid);
    }

    public void delete(Session session) {
        redisService.deleteValues(SESSION_PREFIX + session.sid());
        redisService.removeFromSet(USER_PREFIX + session.email(), session.sid());
    }

    /** 계정의 세션 전부예요. 시간이 지나 사라진 세션은 모음에서도 빼요. */
    public List<Session> list(String email) {
        String userKey = USER_PREFIX + email;
        List<Session> sessions = new ArrayList<>();
        for (String sid : redisService.getSetMembers(userKey)) {
            Optional<Session> session = find(sid);
            if (session.isPresent()) {
                sessions.add(session.get());
            } else {
                redisService.removeFromSet(userKey, sid);
            }
        }
        return sessions;
    }
}
