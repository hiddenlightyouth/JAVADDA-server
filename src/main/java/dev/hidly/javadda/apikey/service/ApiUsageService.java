package dev.hidly.javadda.apikey.service;

import dev.hidly.javadda.apikey.data.dto.ApiKeyDtos.*;
import dev.hidly.javadda.apikey.data.entity.ApiKey;
import dev.hidly.javadda.apikey.data.enums.ApiScope;
import dev.hidly.javadda.apikey.data.repository.ApiKeyRepository;
import dev.hidly.javadda.apikey.data.repository.ApiRequestLogRepository;
import dev.hidly.javadda.common.response.InvalidParameterException;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** API 호출 기록을 날짜, 권한, 주소, 키로 묶어요. keyId가 null이면 모든 키예요. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApiUsageService {
    private static final Map<String, String> SCOPE_LABELS = Arrays.stream(ApiScope.values())
            .collect(Collectors.toMap(ApiScope::getValue, ApiScope::getLabel));
    private final EntityManager em;
    private final ApiRequestLogRepository logs;
    private final ApiKeyRepository keys;

    public Usage usage(Long keyId, int days) {
        if (days < 1 || days > 365) throw new InvalidParameterException();
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(days - 1L);
        String where = " where l.createdAt >= :from" + (keyId == null ? "" : " and l.apiKeyId = :key");
        String sums = "count(l), sum(case when l.status >= 400 then 1 else 0 end), sum(case when l.status = 429 then 1 else 0 end), sum(l.latencyMs)";
        Map<LocalDate, long[]> byDay = new HashMap<>();
        for (Object[] r : rows("select year(l.createdAt), month(l.createdAt), day(l.createdAt), " + sums + " from ApiRequestLog l" + where
                + " group by year(l.createdAt), month(l.createdAt), day(l.createdAt)", from, keyId)) {
            byDay.put(LocalDate.of(num(r[0]).intValue(), num(r[1]).intValue(), num(r[2]).intValue()), new long[]{num(r[3]).longValue(), num(r[4]).longValue()});
        }
        List<Day> daily = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            long[] v = byDay.getOrDefault(d, new long[2]);
            daily.add(new Day(d, v[0], v[1]));
        }
        Totals total = rows("select " + sums + " from ApiRequestLog l" + where, from, keyId).stream().findFirst()
                .map(r -> totals(r, 0)).orElse(new Totals(0, 0, 0, 0));
        List<Group> scopes = groups("l.scope", where, sums, from, keyId, key -> key == null ? "권한 없음" : SCOPE_LABELS.getOrDefault(key, key));
        List<Group> paths = groups("l.path", where, sums, from, keyId, Function.identity());
        List<Group> byKey = List.of();
        if (keyId == null) {
            List<Group> raw = groups("l.apiKeyId", where, sums, from, null, key -> key);
            Map<String, ApiKey> named = keys.findAllById(raw.stream().map(g -> Long.valueOf(g.key())).toList()).stream()
                    .collect(Collectors.toMap(k -> String.valueOf(k.getId()), k -> k));
            byKey = raw.stream().map(g -> {
                ApiKey k = named.get(g.key());
                return new Group(g.key(), k == null ? "지운 키" : k.getName() + ", " + k.getUser().getName(), g.total());
            }).toList();
        }
        List<Request> recent = (keyId == null ? logs.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, 30))
                : logs.findAllByApiKeyIdOrderByCreatedAtDescIdDesc(keyId, PageRequest.of(0, 30))).stream().map(Request::of).toList();
        return new Usage(days, from, today, total, daily, scopes, paths, byKey, recent);
    }

    public long callsToday(Long keyId) {
        return logs.countSince(keyId, LocalDate.now().atStartOfDay());
    }

    private List<Group> groups(String column, String where, String sums, LocalDate from, Long keyId, Function<String, String> label) {
        return rows("select " + column + ", " + sums + " from ApiRequestLog l" + where + " group by " + column, from, keyId).stream()
                .map(r -> {
                    String key = r[0] == null ? null : String.valueOf(r[0]);
                    return new Group(key == null ? "" : key, label.apply(key), totals(r, 1));
                })
                .sorted(Comparator.comparingLong((Group g) -> -g.total().calls()))
                .toList();
    }

    private List<Object[]> rows(String jpql, LocalDate from, Long keyId) {
        var query = em.createQuery(jpql, Object[].class).setParameter("from", from.atStartOfDay());
        if (keyId != null) query.setParameter("key", keyId);
        return query.getResultList();
    }

    private static Totals totals(Object[] r, int at) {
        return new Totals(num(r[at]).longValue(), num(r[at + 1]).longValue(), num(r[at + 2]).longValue(), num(r[at + 3]).longValue());
    }

    private static Number num(Object value) { return value == null ? 0 : (Number) value; }
}
