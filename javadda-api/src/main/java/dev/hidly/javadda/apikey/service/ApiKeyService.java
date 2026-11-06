package dev.hidly.javadda.apikey.service;

import dev.hidly.javadda.apikey.data.dto.ApiKeyDtos.*;
import dev.hidly.javadda.apikey.data.entity.ApiKey;
import dev.hidly.javadda.apikey.data.enums.ApiKeyStatus;
import dev.hidly.javadda.apikey.data.enums.ApiScope;
import dev.hidly.javadda.apikey.data.repository.ApiKeyRepository;
import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.common.response.SliceResponseDto;
import dev.hidly.javadda.admin.data.repository.AdminRepository;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * API 키를 요청하고, 관리자가 승인하거나 거절하고, 권한과 한도를 고쳐요.
 * 사용자는 키를 다섯 개까지(심사 중과 사용 중을 합쳐) 가질 수 있어요. 요청할 때는 키를 만들지 않고,
 * 승인된 뒤 사용자가 발급하면 원문을 그때 한 번만 받아요. 다시 발급하면 예전 키는 바로 쓸 수 없어요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApiKeyService {
    public static final int MAX_KEYS = 5;
    public static final int DEFAULT_PER_MINUTE = 60;
    public static final int DEFAULT_PER_DAY = 10_000;

    private final ApiKeyRepository keys;
    private final ApiUsageService usage;
    private final AuthService auth;
    private final AdminRepository admin;

    public GlobalResponse<List<ScopeInfo>> scopes() {
        return GlobalResponse.ok(Arrays.stream(ApiScope.values()).map(ScopeInfo::of).toList());
    }

    public GlobalResponse<List<KeyView>> mine(String email) {
        User user = auth.getUserEntity(email);
        return GlobalResponse.ok(keys.findAllByUserOrderByCreatedAtDesc(user).stream()
                .map(k -> KeyView.of(k, usage.callsToday(k.getId()), false)).toList());
    }

    @Transactional
    public GlobalResponse<KeyView> request(String email, KeyRequest request) {
        User user = auth.getUserEntity(email);
        if (keys.countByUserAndStatusIn(user, List.of(ApiKeyStatus.PENDING, ApiKeyStatus.APPROVED)) >= MAX_KEYS) {
            throw new ApiKeyException(ErrorCode.API_KEY_LIMIT);
        }
        String site = request.site() == null || request.site().isBlank() ? null : webUrl(request.site().strip());
        List<String> scopes = request.scopes().stream().distinct().map(ApiScope::getValue).toList();
        ApiKey key = keys.save(ApiKey.builder().user(user).name(request.name().strip()).purpose(request.purpose().strip()).site(site)
                .requestedScopes(scopes).scopes(scopes)
                .status(ApiKeyStatus.PENDING).perMinute(DEFAULT_PER_MINUTE).perDay(DEFAULT_PER_DAY)
                .createdAt(LocalDateTime.now()).build());
        log.info("[request] API 키 요청: user={}, key={}, scopes={}", user.getId(), key.getId(), scopes);
        return GlobalResponse.ok(KeyView.of(key, 0, false));
    }

    /** 승인된 내 키를 발급해요. 이미 발급했으면 새 키로 바꿔서 예전 키는 바로 막혀요. 원문은 이 응답에만 있어요. */
    @Transactional
    public GlobalResponse<Created> issue(String email, Long id) {
        ApiKey key = own(email, id);
        if (key.getStatus() != ApiKeyStatus.APPROVED) throw new ApiKeyException(ErrorCode.API_KEY_NOT_ISSUABLE);
        boolean reissue = key.getKeyHash() != null;
        String raw = ApiKeys.generate();
        key.setKeyHash(ApiKeys.hash(raw));
        key.setKeyPrefix(ApiKeys.prefixOf(raw));
        key.setIssuedAt(LocalDateTime.now());
        log.info("[issue] API 키 {}: key={}", reissue ? "재발급" : "발급", id);
        return GlobalResponse.ok(new Created(raw, KeyView.of(key, usage.callsToday(id), false)));
    }

    /** 내 키를 해지해요. 심사 중이면 요청을 거둬요. */
    @Transactional
    public GlobalResponse<Void> revoke(String email, Long id) {
        ApiKey key = own(email, id);
        if (key.getStatus() != ApiKeyStatus.REVOKED) {
            key.setStatus(ApiKeyStatus.REVOKED);
            log.info("[revoke] API 키 해지: key={}", id);
        }
        return GlobalResponse.ok();
    }

    public GlobalResponse<Usage> myUsage(String email, Long id, int days) {
        return GlobalResponse.ok(usage.usage(own(email, id).getId(), days));
    }

    // ---------- 관리자 ----------

    public GlobalResponse<SliceResponseDto<KeyView>> list(String query, String status, int page, int size) {
        if (query.length() > 200) throw new InvalidParameterException();
        String where = " where (lower(k.name) like :q escape '!' or lower(u.email) like :q escape '!' or lower(u.name) like :q escape '!')";
        if (!status.equalsIgnoreCase("all")) where += " and k.status = :status";
        String keyword = "%" + query.trim().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        Map<String, Object> params = status.equalsIgnoreCase("all") ? Map.of("q", keyword)
                : Map.of("q", keyword, "status", ApiKeyStatus.from(status));
        return GlobalResponse.ok(admin.page("select k from ApiKey k join fetch k.user u" + where
                        + " order by case when k.status = dev.hidly.javadda.apikey.data.enums.ApiKeyStatus.PENDING then 0 else 1 end, k.createdAt desc, k.id desc",
                ApiKey.class, params, page, size, k -> KeyView.of(k, usage.callsToday(k.getId()), true)));
    }

    public GlobalResponse<KeyView> detail(Long id) {
        ApiKey key = keys.findById(id).orElseThrow(ApiKeyService::missing);
        return GlobalResponse.ok(KeyView.of(key, usage.callsToday(id), true));
    }

    public GlobalResponse<Usage> keyUsage(Long id, int days) {
        keys.findById(id).orElseThrow(ApiKeyService::missing);
        return GlobalResponse.ok(usage.usage(id, days));
    }

    public GlobalResponse<Summary> summary(int days) {
        return GlobalResponse.ok(new Summary(keys.countByStatus(ApiKeyStatus.PENDING), keys.countByStatus(ApiKeyStatus.APPROVED), usage.usage(null, days)));
    }

    /** 관리자가 상태(승인, 거절, 해지), 권한, 한도, 기간, 메모를 고쳐요. 해지한 키는 바꿀 수 없어요. */
    @Transactional
    public GlobalResponse<KeyView> update(String actor, Long id, KeyUpdate update) {
        ApiKey key = keys.findById(id).orElseThrow(ApiKeyService::missing);
        if (key.getStatus() == ApiKeyStatus.REVOKED) throw new ApiKeyException(ErrorCode.API_KEY_CLOSED);
        if (update.scopes() != null) key.setScopes(update.scopes().stream().distinct().map(ApiScope::getValue).toList());
        if (update.perMinute() != null) key.setPerMinute(update.perMinute());
        if (update.perDay() != null) key.setPerDay(update.perDay());
        if (Boolean.TRUE.equals(update.clearExpiry())) key.setExpiresAt(null);
        else if (update.expiresAt() != null) key.setExpiresAt(update.expiresAt());
        if (update.note() != null) key.setNote(update.note().isBlank() ? null : update.note().strip());
        if (update.status() != null && update.status() != key.getStatus()) {
            if (update.status() == ApiKeyStatus.PENDING) throw new InvalidParameterException();
            key.setStatus(update.status());
            key.setReviewedBy(actor);
            key.setReviewedAt(LocalDateTime.now());
        }
        if (key.getStatus() == ApiKeyStatus.APPROVED && key.getScopes().isEmpty()) throw new InvalidParameterException();
        log.info("[update] 관리자 API 키 변경: actor={}, key={}, status={}, scopes={}", actor, id, key.getStatus(), key.getScopes());
        return GlobalResponse.ok(KeyView.of(key, usage.callsToday(id), true));
    }

    private ApiKey own(String email, Long id) {
        User user = auth.getUserEntity(email);
        ApiKey key = keys.findById(id).orElseThrow(ApiKeyService::missing);
        if (!key.getUser().getId().equals(user.getId())) throw missing();
        return key;
    }

    private static ApiKeyException missing() { return new ApiKeyException(ErrorCode.DATA_NOT_FOUND); }

    private static String webUrl(String value) {
        try {
            URI uri = URI.create(value);
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null || uri.getUserInfo() != null) throw new IllegalArgumentException();
            return value;
        } catch (IllegalArgumentException e) {
            throw new InvalidParameterException();
        }
    }
}
