package dev.hidly.javadda.admin.service;

import dev.hidly.javadda.admin.data.dto.AdminDtos.*;
import dev.hidly.javadda.admin.data.repository.AdminRepository;
import dev.hidly.javadda.ai.data.entity.AiCall;
import dev.hidly.javadda.ai.data.entity.AiCallContent;
import dev.hidly.javadda.ai.service.AiPricing;
import dev.hidly.javadda.ai.service.AiProperties;
import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.response.*;
import dev.hidly.javadda.common.security.JwtTokenProvider;
import dev.hidly.javadda.common.security.SessionStore;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.crawl.data.repository.CrawlSourceRepository;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.repository.LoginHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.net.URI;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AdminService {
    private final AdminRepository repository;
    private final SessionStore sessions;
    private final JwtTokenProvider tokens;
    private final LoginHistoryRepository logins;
    private final CrawlSourceRepository sources;
    private final AiPricing pricing;
    private final AiService ai;
    private final AiProperties aiProperties;
    private final PasswordEncoder passwordEncoder;
    private static final SecureRandom RANDOM = new SecureRandom();
    /** 헷갈리는 글자(0, O, 1, l, I)를 뺀 임시 비밀번호 글자예요. */
    private static final String TEMP_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";

    public GlobalResponse<Overview> overview() {
        return GlobalResponse.ok(new Overview(count("User"), repository.count("select count(u) from User u where u.role = dev.hidly.javadda.user.data.enums.UserRole.ADMIN"),
                count("JobPosting"), repository.count("select count(p) from JobPosting p where p.closedAt is null"), count("Company"),
                count("Resume"), count("AnalysisReport"), count("Contest"), count("BlogPost"), count("AiCall"),
                repository.count("select count(a) from AiCall a where a.success = false")));
    }
    private long count(String entity) { return repository.count("select count(e) from " + entity + " e"); }
    private String keyword(String query) {
        if (query.length() > 200) throw new InvalidParameterException();
        return "%" + query.trim().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
    public GlobalResponse<SliceResponseDto<Member>> users(String query, String role, String status, int page, int size) {
        if (!role.matches("ALL|USER|ADMIN") || !status.matches("ALL|ACTIVE|SUSPENDED")) throw new InvalidParameterException();
        String where = " where (lower(u.email) like :q escape '!' or lower(u.name) like :q escape '!')";
        if (!role.equals("ALL")) where += " and u.role = dev.hidly.javadda.user.data.enums.UserRole." + role;
        if (!status.equals("ALL")) where += status.equals("SUSPENDED") ? " and u.suspendedAt is not null" : " and u.suspendedAt is null";
        return GlobalResponse.ok(repository.page("select u from User u" + where + " order by u.id desc", User.class, Map.of("q", keyword(query)), page, size, Member::from));
    }
    public GlobalResponse<MemberDetail> user(Long id) {
        User user = require(User.class, id);
        return GlobalResponse.ok(new MemberDetail(Member.from(user), sessions.list(user.getEmail()).stream()
                .map(s -> new Device(s.sid(), s.deviceName(), s.ipAddress(), s.createdAt(), s.lastUsedAt())).toList(),
                logins.findAllByUserOrderByLoggedInAtDescIdDesc(user, PageRequest.of(0, 20)).stream()
                        .map(l -> new Login(l.getId(), l.getDeviceName(), l.getIpAddress(), l.getLoggedInAt())).toList()));
    }
    @Transactional
    public GlobalResponse<Void> role(String actor, Long id, RoleUpdate update) {
        User user = require(User.class, id);
        if (user.getEmail().equals(actor)) throw denied();
        if (user.getRole() != update.role()) {
            user.setRole(update.role());
            revoke(user);
            log.info("[role] 관리자 회원 권한 변경: actor={}, user={}, role={}", actor, id, update.role());
        }
        return GlobalResponse.ok();
    }
    @Transactional
    public GlobalResponse<PasswordReset> resetPassword(String actor, Long id) {
        User user = require(User.class, id);
        if (user.getEmail().equals(actor)) throw denied();
        if (user.isSocialOnly()) throw new GlobalException(ErrorCode.PASSWORD_RESET_SOCIAL_ONLY) {};
        StringBuilder temp = new StringBuilder(12);
        for (int i = 0; i < 12; i++) temp.append(TEMP_CHARS.charAt(RANDOM.nextInt(TEMP_CHARS.length())));
        user.setPassword(passwordEncoder.encode(temp));
        user.setPasswordChangeRequired(true);
        revoke(user);
        log.info("[resetPassword] 관리자 비밀번호 초기화: actor={}, user={}", actor, id);
        return GlobalResponse.ok(new PasswordReset(temp.toString()));
    }
    /** 이용을 정지하면 모든 기기에서 로그아웃시키고, 해제하면 다시 로그인할 수 있어요. 내 계정은 바꿀 수 없어요. */
    @Transactional
    public GlobalResponse<Void> suspend(String actor, Long id, SuspensionUpdate update) {
        User user = require(User.class, id);
        if (user.getEmail().equals(actor)) throw denied();
        if (update.suspended()) {
            String reason = update.reason() == null || update.reason().isBlank() ? null : update.reason().strip();
            if (!user.isSuspended()) user.setSuspendedAt(LocalDateTime.now());
            user.setSuspendReason(reason);
            revoke(user);
        } else {
            user.setSuspendedAt(null);
            user.setSuspendReason(null);
        }
        log.info("[suspend] 관리자 이용 정지 변경: actor={}, user={}, suspended={}", actor, id, update.suspended());
        return GlobalResponse.ok();
    }
    public GlobalResponse<Void> revokeSessions(String actor, Long id, String sid) {
        User user = require(User.class, id);
        if (user.getEmail().equals(actor)) throw denied();
        if (sid == null) revoke(user);
        else {
            var session = sessions.find(sid).filter(s -> s.email().equals(user.getEmail())).orElseThrow(() -> missing());
            sessions.delete(session);
        }
        log.info("[revokeSessions] 관리자 로그인 해제: actor={}, user={}", actor, id);
        return GlobalResponse.ok();
    }
    private void revoke(User user) {
        sessions.list(user.getEmail()).forEach(sessions::delete);
        tokens.deleteLegacyRefreshToken(user.getEmail());
    }
    public GlobalResponse<SliceResponseDto<Posting>> postings(String query, String status, int page, int size) {
        if (!status.matches("ALL|OPEN|CLOSED")) throw new InvalidParameterException();
        String where = " where (lower(p.title) like :q escape '!' or lower(c.name) like :q escape '!')";
        if (!status.equals("ALL")) where += status.equals("OPEN") ? " and p.closedAt is null" : " and p.closedAt is not null";
        return GlobalResponse.ok(repository.page("select p from JobPosting p join fetch p.company c" + where + " order by p.postedAt desc, p.id", JobPosting.class, Map.of("q", keyword(query)), page, size, Posting::from));
    }
    @Transactional
    public GlobalResponse<Void> updatePosting(String actor, String id, PostingUpdate r) {
        webUrl(r.url());
        JobPosting p = require(JobPosting.class, id);
        p.setTitle(r.title().trim()); p.setFamily(r.family()); p.setCareer(r.career()); p.setLocation(r.location().trim());
        p.setDeadline(r.deadline()); p.setRequired(r.required()); p.setPreferred(r.preferred()); p.setSummary(r.summary().trim()); p.setUrl(r.url());
        p.setClosedAt(r.closed() ? (p.getClosedAt() == null ? LocalDateTime.now() : p.getClosedAt()) : null);
        log.info("[updatePosting] 관리자 공고 수정: actor={}, posting={}", actor, id);
        return GlobalResponse.ok();
    }
    public GlobalResponse<SliceResponseDto<Business>> companies(String query, int page, int size) {
        return GlobalResponse.ok(repository.page("select c from Company c where lower(c.name) like :q escape '!' order by c.displayOrder, c.id", Company.class, Map.of("q", keyword(query)), page, size, Business::from));
    }
    @Transactional
    public GlobalResponse<Void> updateCompany(String actor, String id, CompanyUpdate r) {
        webUrl(r.site());
        if (r.techBlog() != null && !r.techBlog().isBlank()) webUrl(r.techBlog());
        Company c = require(Company.class, id);
        c.setName(r.name().trim()); c.setInitial(r.initial().trim()); c.setIndustry(r.industry().trim()); c.setSite(r.site());
        c.setTechBlog(r.techBlog()); c.setCategory(r.category()); c.setDisplayOrder(r.displayOrder());
        log.info("[updateCompany] 관리자 기업 수정: actor={}, company={}", actor, id);
        return GlobalResponse.ok();
    }
    public GlobalResponse<SliceResponseDto<AiCallRow>> aiCalls(boolean failed, int page, int size) {
        return GlobalResponse.ok(repository.page("select a from AiCall a" + (failed ? " where a.success = false" : "") + " order by a.createdAt desc, a.id desc", AiCall.class, Map.of(), page, size, this::row));
    }
    private AiCallRow row(AiCall a) {
        return new AiCallRow(a.getId(), a.getProvider().name(), a.getModel(), a.getPurpose(), a.getInputTokens(), a.getOutputTokens(),
                a.getLatencyMs(), a.isSuccess(), a.getError(), a.getCreatedAt(), pricing.cost(a.getModel(), a.getInputTokens(), a.getOutputTokens()));
    }
    /** 호출 하나와 그때 보낸 입력, 받은 답, 지금의 시스템 프롬프트예요. */
    public GlobalResponse<AiCallDetail> aiCall(Long id) {
        AiCall call = require(AiCall.class, id);
        AiCallContent content = repository.find(AiCallContent.class, id);
        return GlobalResponse.ok(new AiCallDetail(row(call), ai.systemPrompt(call.getPurpose()).orElse(null),
                content == null ? null : content.getInput(), content == null ? null : content.getOutput(), aiProperties.logRetentionDaysOrDefault()));
    }

    /** 기간 안의 AI 호출을 날짜, 모델, 용도로 묶어요. 비용은 설정한 단가로 어림한 달러예요. days는 1부터 365까지, 0이면 전체예요. */
    public GlobalResponse<AiUsage> aiUsage(int days) {
        if (days < 0 || days > 365) throw new InvalidParameterException();
        LocalDate today = LocalDate.now();
        LocalDate from = days == 0 ? null : today.minusDays(days - 1L);
        List<Object[]> rows = repository.rows("select year(a.createdAt), month(a.createdAt), day(a.createdAt), a.model, a.purpose, count(a), "
                + "sum(case when a.success = true then 0 else 1 end), sum(a.inputTokens), sum(a.outputTokens), sum(a.latencyMs) from AiCall a "
                + "where a.createdAt >= :from group by year(a.createdAt), month(a.createdAt), day(a.createdAt), a.model, a.purpose",
                Map.of("from", (from == null ? LocalDate.of(2000, 1, 1) : from).atStartOfDay()));
        Tally total = new Tally();
        Map<LocalDate, Tally> daily = new HashMap<>();
        Map<String, Tally> models = new HashMap<>();
        Map<String, Tally> purposes = new HashMap<>();
        for (Object[] r : rows) {
            LocalDate date = LocalDate.of(num(r[0]).intValue(), num(r[1]).intValue(), num(r[2]).intValue());
            String model = (String) r[3];
            long calls = num(r[5]).longValue(), failures = num(r[6]).longValue(), in = num(r[7]).longValue(), out = num(r[8]).longValue(), latency = num(r[9]).longValue();
            Double cost = pricing.cost(model, in, out);
            for (Tally t : List.of(total, daily.computeIfAbsent(date, d -> new Tally()), models.computeIfAbsent(model, m -> new Tally()), purposes.computeIfAbsent((String) r[4], p -> new Tally())))
                t.add(calls, failures, in, out, cost, latency);
        }
        LocalDate first = from != null ? from : daily.keySet().stream().min(Comparator.naturalOrder()).orElse(today);
        List<AiDay> dayList = new ArrayList<>();
        for (LocalDate d = first; !d.isAfter(today); d = d.plusDays(1)) {
            Tally t = daily.getOrDefault(d, new Tally());
            dayList.add(new AiDay(d, t.calls, t.failures, t.in, t.out, t.cost));
        }
        AiTotals previous = null;
        if (from != null) {
            Tally before = new Tally();
            for (Object[] r : repository.rows("select a.model, count(a), sum(case when a.success = true then 0 else 1 end), sum(a.inputTokens), sum(a.outputTokens), sum(a.latencyMs) "
                    + "from AiCall a where a.createdAt >= :from and a.createdAt < :to group by a.model",
                    Map.of("from", from.minusDays(days).atStartOfDay(), "to", from.atStartOfDay()))) {
                long in = num(r[3]).longValue(), out = num(r[4]).longValue();
                before.add(num(r[1]).longValue(), num(r[2]).longValue(), in, out, pricing.cost((String) r[0], in, out), num(r[5]).longValue());
            }
            previous = before.totals();
        }
        return GlobalResponse.ok(new AiUsage(days, first, today, pricing.krwPerUsd(), total.totals(), previous, dayList,
                groups(models, true), groups(purposes, false)));
    }
    private List<AiGroup> groups(Map<String, Tally> tallies, boolean model) {
        return tallies.entrySet().stream()
                .sorted(Comparator.comparingDouble((Map.Entry<String, Tally> e) -> -e.getValue().cost).thenComparingLong(e -> -e.getValue().calls))
                .map(e -> {
                    var price = model ? pricing.of(e.getKey()).orElse(null) : null;
                    return new AiGroup(e.getKey(), price == null ? e.getKey() : price.label(), price == null ? null : price.provider(),
                            e.getValue().totals(), price == null ? null : price.input(), price == null ? null : price.output());
                }).toList();
    }
    private static Number num(Object value) { return value == null ? 0 : (Number) value; }
    private static final class Tally {
        long calls, failures, in, out, unpriced, latency;
        double cost;
        void add(long calls, long failures, long in, long out, Double cost, long latency) {
            this.calls += calls; this.failures += failures; this.in += in; this.out += out; this.latency += latency;
            if (cost == null) unpriced += calls; else this.cost += cost;
        }
        AiTotals totals() { return new AiTotals(calls, failures, in, out, cost, unpriced, latency); }
    }
    @Transactional
    public GlobalResponse<Void> enableSource(String actor, Long id, boolean enabled) {
        if (sources.updateEnabled(id, enabled) == 0) throw missing();
        log.info("[enableSource] 관리자 수집 활성화 변경: actor={}, source={}, enabled={}", actor, id, enabled);
        return GlobalResponse.ok();
    }
    private <T> T require(Class<T> type, Object id) {
        T entity = repository.find(type, id);
        if (entity == null) throw missing();
        return entity;
    }
    private GlobalException missing() { return new GlobalException(ErrorCode.DATA_NOT_FOUND) {}; }
    private GlobalException denied() { return new GlobalException(ErrorCode.ACCESS_DENIED) {}; }
    private void webUrl(String value) {
        try {
            URI uri = URI.create(value);
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null || uri.getUserInfo() != null) throw new IllegalArgumentException();
        } catch (IllegalArgumentException e) { throw new InvalidParameterException(); }
    }
}
