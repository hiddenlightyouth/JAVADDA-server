package dev.hidly.javadda.admin.service;

import dev.hidly.javadda.admin.data.dto.AdminDtos.*;
import dev.hidly.javadda.admin.data.repository.AdminRepository;
import dev.hidly.javadda.ai.data.entity.AiCall;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.net.URI;
import java.time.LocalDateTime;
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
    public GlobalResponse<SliceResponseDto<Member>> users(String query, String role, int page, int size) {
        if (!role.matches("ALL|USER|ADMIN")) throw new InvalidParameterException();
        String where = " where (lower(u.email) like :q escape '!' or lower(u.name) like :q escape '!')";
        if (!role.equals("ALL")) where += " and u.role = dev.hidly.javadda.user.data.enums.UserRole." + role;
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
    public GlobalResponse<SliceResponseDto<AiCall>> aiCalls(boolean failed, int page, int size) {
        return GlobalResponse.ok(repository.page("select a from AiCall a" + (failed ? " where a.success = false" : "") + " order by a.createdAt desc, a.id desc", AiCall.class, Map.of(), page, size, a -> a));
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
