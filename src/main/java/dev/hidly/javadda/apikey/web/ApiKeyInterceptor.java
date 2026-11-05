package dev.hidly.javadda.apikey.web;

import dev.hidly.javadda.apikey.data.entity.ApiKey;
import dev.hidly.javadda.apikey.data.entity.ApiRequestLog;
import dev.hidly.javadda.apikey.data.enums.ApiKeyStatus;
import dev.hidly.javadda.apikey.data.repository.ApiKeyRepository;
import dev.hidly.javadda.apikey.data.repository.ApiRequestLogRepository;
import dev.hidly.javadda.apikey.service.ApiKeyException;
import dev.hidly.javadda.apikey.service.ApiKeys;
import dev.hidly.javadda.apikey.service.ApiRateLimiter;
import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.web.ClientInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.time.LocalDateTime;

/**
 * 공개 API(/api/public/v1)의 문지기예요. `X-API-Key` 헤더의 키가 승인됐는지, 기간이 남았는지, 이 API의 권한이 있는지,
 * 호출 한도 안인지 보고, 키를 알 수 있는 호출은 모두 기록해요(막힌 호출 포함).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApiKeyInterceptor implements HandlerInterceptor {
    public static final String HEADER = "X-API-Key";
    private static final String KEY_ATTRIBUTE = ApiKeyInterceptor.class.getName() + ".key";
    private static final String SCOPE_ATTRIBUTE = ApiKeyInterceptor.class.getName() + ".scope";
    private static final String STARTED_ATTRIBUTE = ApiKeyInterceptor.class.getName() + ".started";

    private final ApiKeyRepository keys;
    private final ApiRequestLogRepository logs;
    private final ApiRateLimiter limiter;
    private final TransactionTemplate transactions;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) return true;
        RequireScope required = method.getMethodAnnotation(RequireScope.class);
        if (required == null) return true;
        request.setAttribute(STARTED_ATTRIBUTE, System.currentTimeMillis());
        String raw = request.getHeader(HEADER);
        if (raw == null || raw.isBlank()) throw new ApiKeyException(ErrorCode.API_KEY_REQUIRED);
        ApiKey key = keys.findByKeyHash(ApiKeys.hash(raw.strip())).orElseThrow(() -> new ApiKeyException(ErrorCode.API_KEY_INVALID));
        String scope = required.value().getValue();
        if (key.getStatus() != ApiKeyStatus.APPROVED) fail(request, key, scope, ErrorCode.API_KEY_NOT_APPROVED);
        if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(LocalDateTime.now())) fail(request, key, scope, ErrorCode.API_KEY_EXPIRED);
        if (!key.getScopes().contains(scope)) fail(request, key, scope, ErrorCode.API_SCOPE_DENIED);
        ApiRateLimiter.Result rate = limiter.hit(key);
        response.setHeader("X-RateLimit-Limit", String.valueOf(key.getPerDay()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, key.getPerDay() - rate.usedToday())));
        if (rate.limited()) {
            response.setHeader("Retry-After", String.valueOf(rate.retryAfter()));
            fail(request, key, scope, ErrorCode.API_RATE_LIMITED);
        }
        request.setAttribute(KEY_ATTRIBUTE, key.getId());
        request.setAttribute(SCOPE_ATTRIBUTE, scope);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (request.getAttribute(KEY_ATTRIBUTE) instanceof Long id) {
            record(request, id, (String) request.getAttribute(SCOPE_ATTRIBUTE), response.getStatus() < 400 && ex != null ? 500 : response.getStatus());
        }
    }

    private void fail(HttpServletRequest request, ApiKey key, String scope, ErrorCode code) {
        record(request, key.getId(), scope, code.getHttpStatus());
        throw new ApiKeyException(code);
    }

    private void record(HttpServletRequest request, Long keyId, String scope, int status) {
        try {
            Object started = request.getAttribute(STARTED_ATTRIBUTE);
            Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            String path = pattern == null ? request.getRequestURI() : pattern.toString();
            LocalDateTime now = LocalDateTime.now();
            transactions.executeWithoutResult(tx -> {
                logs.save(ApiRequestLog.builder().apiKeyId(keyId).scope(scope).method(request.getMethod())
                        .path(path.length() > 200 ? path.substring(0, 200) : path).status(status)
                        .latencyMs(started instanceof Long s ? System.currentTimeMillis() - s : 0)
                        .ipAddress(ClientInfo.from(request).ipAddress()).createdAt(now).build());
                keys.touch(keyId, now, now.minusMinutes(1));
            });
        } catch (RuntimeException e) {
            log.warn("[record] API 호출 기록 실패: {}", e.getMessage());
        }
    }
}
