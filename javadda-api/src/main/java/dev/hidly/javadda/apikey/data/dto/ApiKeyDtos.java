package dev.hidly.javadda.apikey.data.dto;

import dev.hidly.javadda.apikey.data.entity.ApiKey;
import dev.hidly.javadda.apikey.data.entity.ApiRequestLog;
import dev.hidly.javadda.apikey.data.enums.ApiKeyStatus;
import dev.hidly.javadda.apikey.data.enums.ApiScope;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** API 키 요청과 응답이에요. 키 원문은 발급할 때의 응답(Created)에만 있어요. */
public final class ApiKeyDtos {
    private ApiKeyDtos() {}

    /** 고를 수 있는 권한 하나예요. 화면의 권한 고르기와 문서에 써요. */
    public record ScopeInfo(String value, String label, String description) {
        public static ScopeInfo of(ApiScope scope) { return new ScopeInfo(scope.getValue(), scope.getLabel(), scope.getDescription()); }
    }

    public record KeyRequest(@NotBlank @Size(max = 100) String name,
                             @NotBlank @Size(min = 10, max = 2000) String purpose,
                             @Size(max = 500) String site,
                             @NotEmpty @Size(max = 20) List<@NotNull ApiScope> scopes) {}

    /** 관리자가 키를 고쳐요. 값이 null이면 그대로 둬요. */
    public record KeyUpdate(ApiKeyStatus status,
                            @Size(max = 20) List<@NotNull ApiScope> scopes,
                            @Min(1) @Max(10000) Integer perMinute,
                            @Min(1) @Max(10000000) Integer perDay,
                            LocalDateTime expiresAt,
                            Boolean clearExpiry,
                            @Size(max = 1000) String note) {}

    public record Owner(Long id, String name, String email) {}

    /** 키 하나예요. owner와 reviewedBy는 관리자 응답에만 있어요. */
    public record KeyView(Long id, String name, String purpose, String site, String prefix, ApiKeyStatus status,
                          List<String> requestedScopes, List<String> scopes, int perMinute, int perDay,
                          LocalDateTime expiresAt, String note, LocalDateTime createdAt, LocalDateTime reviewedAt,
                          LocalDateTime lastUsedAt, LocalDateTime issuedAt, long callsToday, Owner owner, String reviewedBy) {
        public static KeyView of(ApiKey k, long callsToday, boolean admin) {
            return new KeyView(k.getId(), k.getName(), k.getPurpose(), k.getSite(), k.getKeyPrefix(), k.getStatus(),
                    k.getRequestedScopes(), k.getScopes(), k.getPerMinute(), k.getPerDay(), k.getExpiresAt(), k.getNote(),
                    k.getCreatedAt(), k.getReviewedAt(), k.getLastUsedAt(), k.getIssuedAt(), callsToday,
                    admin ? new Owner(k.getUser().getId(), k.getUser().getName(), k.getUser().getEmail()) : null,
                    admin ? k.getReviewedBy() : null);
        }
    }

    /** 키를 발급(재발급)한 직후의 응답이에요. key는 이때 한 번만 보여줘요. */
    public record Created(String key, KeyView apiKey) {}

    public record Request(Long id, Long apiKeyId, String scope, String method, String path, int status, long latencyMs,
                          LocalDateTime createdAt) {
        public static Request of(ApiRequestLog l) {
            return new Request(l.getId(), l.getApiKeyId(), l.getScope(), l.getMethod(), l.getPath(), l.getStatus(), l.getLatencyMs(), l.getCreatedAt());
        }
    }

    /** 합계예요. errors는 4xx와 5xx, limited는 그중 한도를 넘은(429) 수예요. */
    public record Totals(long calls, long errors, long limited, long latencyMs) {}

    public record Day(LocalDate date, long calls, long errors) {}

    public record Group(String key, String label, Totals total) {}

    /** keys는 전체 사용량(관리자)에만 있어요. */
    public record Usage(int days, LocalDate from, LocalDate to, Totals total, List<Day> daily, List<Group> scopes,
                        List<Group> paths, List<Group> keys, List<Request> recent) {}

    /** 관리자 화면 맨 위의 숫자예요. */
    public record Summary(long pending, long approved, Usage usage) {}
}
