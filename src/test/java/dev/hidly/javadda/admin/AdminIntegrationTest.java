package dev.hidly.javadda.admin;

import dev.hidly.javadda.common.security.JwtTokenProvider;
import dev.hidly.javadda.common.security.SessionStore;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.enums.UserRole;
import dev.hidly.javadda.user.data.repository.UserRepository;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.repository.JobPostingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"crawl.enabled=false", "crawl.on-startup=false"})
@AutoConfigureMockMvc
@Transactional
class AdminIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired JobPostingRepository postings;
    @Autowired dev.hidly.javadda.company.data.repository.CompanyRepository companies;
    @Autowired dev.hidly.javadda.crawl.data.repository.CrawlSourceRepository sources;
    @Autowired jakarta.persistence.EntityManager em;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    @MockitoBean SessionStore sessions;
    @MockitoBean JwtTokenProvider tokens;

    private User member(UserRole role) {
        return users.saveAndFlush(User.builder().email("admin-test-" + UUID.randomUUID() + "@example.com")
                .name("관리자 테스트").password("unused").role(role).build());
    }

    @Test void anonymousAndRegularMembersCannotAccessAdmin() throws Exception {
        mvc.perform(get("/api/v1/admin/manage/overview")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/manage/users").with(user("member").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/manage/postings/test").with(user("member").roles("USER"))
                .contentType("application/json").content("{}")) .andExpect(status().isForbidden());
    }

    @Test void adminResetsPasswordOnceAndLogsOut() throws Exception {
        User member = member(UserRole.USER);
        String body = mvc.perform(post("/api/v1/admin/manage/users/" + member.getId() + "/password").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.password").isString())
                .andReturn().getResponse().getContentAsString();
        String temp = com.jayway.jsonpath.JsonPath.read(body, "$.data.password");
        assertEquals(12, temp.length());
        em.flush();
        em.clear();
        assertTrue(passwordEncoder.matches(temp, users.findById(member.getId()).orElseThrow().getPassword()));
        assertTrue(users.findById(member.getId()).orElseThrow().isPasswordChangeRequired());
        verify(sessions).list(member.getEmail());

        User social = users.saveAndFlush(User.builder().email("admin-social-" + UUID.randomUUID() + "@example.com")
                .name("소셜").password("unused").socialOnly(true).build());
        mvc.perform(post("/api/v1/admin/manage/users/" + social.getId() + "/password").with(user("operator").roles("ADMIN")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("C4007"));
        mvc.perform(post("/api/v1/admin/manage/users/" + member.getId() + "/password").with(user(member.getEmail()).roles("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/manage/users/" + member.getId() + "/password").with(user("member").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test void adminSuspendsAndRestoresMember() throws Exception {
        User member = member(UserRole.USER);
        mvc.perform(patch("/api/v1/admin/manage/users/" + member.getId() + "/suspension").with(user("operator").roles("ADMIN"))
                .contentType("application/json").content("{\"suspended\":true,\"reason\":\" 스팸 \"}")).andExpect(status().isOk());
        em.flush();
        em.clear();
        User suspended = users.findById(member.getId()).orElseThrow();
        assertTrue(suspended.isSuspended());
        assertEquals("스팸", suspended.getSuspendReason());
        verify(sessions).list(member.getEmail());
        mvc.perform(get("/api/v1/admin/manage/users").param("status", "SUSPENDED").param("query", member.getEmail())
                .with(user("operator").roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].suspendReason").value("스팸"));
        mvc.perform(patch("/api/v1/admin/manage/users/" + member.getId() + "/suspension").with(user("operator").roles("ADMIN"))
                .contentType("application/json").content("{\"suspended\":false}")).andExpect(status().isOk());
        em.flush();
        em.clear();
        assertFalse(users.findById(member.getId()).orElseThrow().isSuspended());
        mvc.perform(patch("/api/v1/admin/manage/users/" + member.getId() + "/suspension").with(user(member.getEmail()).roles("ADMIN"))
                .contentType("application/json").content("{\"suspended\":true}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/manage/users").param("status", "WRONG").with(user("operator").roles("ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test void overviewAndPagedQueriesRunAgainstDatabase() throws Exception {
        User member = member(UserRole.USER);
        mvc.perform(get("/api/v1/admin/manage/overview").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.users").isNumber());
        mvc.perform(get("/api/v1/admin/manage/users").param("query", member.getEmail()).with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].id").value(member.getId()))
                .andExpect(jsonPath("$.data.items[0].password").doesNotExist());
        for (String resource : List.of("postings", "companies", "ai-calls")) {
            mvc.perform(get("/api/v1/admin/manage/" + resource).with(user("operator").roles("ADMIN")))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray());
        }
        mvc.perform(get("/api/v1/admin/manage/users").param("page", "-1").with(user("operator").roles("ADMIN"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/manage/postings").param("status", "invalid").with(user("operator").roles("ADMIN"))).andExpect(status().isBadRequest());
    }

    @Test void aiUsageGroupsCallsAndEstimatesCost() throws Exception {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        for (boolean success : List.of(true, true, false)) {
            em.persist(dev.hidly.javadda.ai.data.entity.AiCall.builder().provider(dev.hidly.javadda.ai.data.enums.AiProvider.CLAUDE)
                    .model("claude-sonnet-5-5").purpose("usage-test").inputTokens(1_000_000).outputTokens(100_000)
                    .latencyMs(1000).success(success).error(success ? null : "fail").createdAt(now).build());
        }
        em.persist(dev.hidly.javadda.ai.data.entity.AiCall.builder().provider(dev.hidly.javadda.ai.data.enums.AiProvider.OPENAI)
                .model("unknown-model").purpose("usage-test").inputTokens(10).outputTokens(10).latencyMs(10).success(true).createdAt(now).build());
        em.flush();
        mvc.perform(get("/api/v1/admin/manage/ai-usage").param("days", "7").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.daily.length()").value(7))
                .andExpect(jsonPath("$.data.previous").exists())
                .andExpect(jsonPath("$.data.purposes[?(@.key == 'usage-test')].total.calls").value(4))
                .andExpect(jsonPath("$.data.purposes[?(@.key == 'usage-test')].total.failures").value(1))
                .andExpect(jsonPath("$.data.purposes[?(@.key == 'usage-test')].total.unpricedCalls").value(1))
                .andExpect(jsonPath("$.data.models[?(@.key == 'claude-sonnet-5-5')].total.cost").value(9.0))
                .andExpect(jsonPath("$.data.models[?(@.key == 'claude-sonnet-5-5')].inputPrice").value(2.0));
        mvc.perform(get("/api/v1/admin/manage/ai-usage").param("days", "0").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.previous").doesNotExist());
        mvc.perform(get("/api/v1/admin/manage/ai-usage").param("days", "400").with(user("operator").roles("ADMIN")))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/manage/ai-usage").with(user("member").roles("USER"))).andExpect(status().isForbidden());
    }

    @Test void aiCallDetailShowsStoredInputOutputAndCurrentPrompt() throws Exception {
        var call = dev.hidly.javadda.ai.data.entity.AiCall.builder().provider(dev.hidly.javadda.ai.data.enums.AiProvider.CLAUDE)
                .model("claude-sonnet-5-5").purpose("posting").inputTokens(10).outputTokens(5).latencyMs(10).success(true)
                .createdAt(java.time.LocalDateTime.now()).build();
        em.persist(call);
        em.persist(dev.hidly.javadda.ai.data.entity.AiCallContent.builder().callId(call.getId()).input("{\"title\":\"백엔드\"}")
                .output("{\"required\":[]}").createdAt(call.getCreatedAt()).build());
        em.flush();
        mvc.perform(get("/api/v1/admin/manage/ai-calls/" + call.getId()).with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.call.purpose").value("posting"))
                .andExpect(jsonPath("$.data.input").value("{\"title\":\"백엔드\"}"))
                .andExpect(jsonPath("$.data.output").value("{\"required\":[]}"))
                .andExpect(jsonPath("$.data.system").isString())
                .andExpect(jsonPath("$.data.retentionDays").value(30));
        mvc.perform(get("/api/v1/admin/manage/ai-calls/" + call.getId()).with(user("member").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/manage/ai-calls/999999999").with(user("operator").roles("ADMIN"))).andExpect(status().isNotFound());
    }

    @Test void roleChangeRevokesSessionsAndSelfChangeIsForbidden() throws Exception {
        User member = member(UserRole.USER);
        when(sessions.list(member.getEmail())).thenReturn(List.of());
        String path = "/api/v1/admin/manage/users/" + member.getId() + "/role";
        mvc.perform(patch(path).with(user("operator").roles("ADMIN")).contentType("application/json").content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk());
        assertEquals(UserRole.ADMIN, users.findById(member.getId()).orElseThrow().getRole());
        verify(tokens).deleteLegacyRefreshToken(member.getEmail());
        mvc.perform(patch(path).with(user(member.getEmail()).roles("ADMIN")).contentType("application/json").content("{\"role\":\"USER\"}"))
                .andExpect(status().isForbidden());
    }

    @Test void memberDetailNeverExposesRefreshTokensAndCannotRevokeAnotherUsersSession() throws Exception {
        User member = member(UserRole.USER);
        var session = new SessionStore.Session("test-sid", member.getEmail(), "테스트 기기", "agent", "127.0.0.1", null, null, "SECRET_REFRESH");
        when(sessions.list(member.getEmail())).thenReturn(List.of(session));
        mvc.perform(get("/api/v1/admin/manage/users/" + member.getId()).with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.sessions[0].id").value("test-sid"))
                .andExpect(jsonPath("$.data.sessions[0].refreshToken").doesNotExist());
        when(sessions.find("foreign")).thenReturn(java.util.Optional.of(new SessionStore.Session("foreign", "other@example.com", null, null, null, null, null, "secret")));
        mvc.perform(delete("/api/v1/admin/manage/users/" + member.getId() + "/sessions/foreign").with(user("operator").roles("ADMIN")))
                .andExpect(status().isNotFound());
        verify(sessions, never()).delete(any());
    }

    @Test void crawlResultAndEnabledSettingDoNotOverwriteEachOther() throws Exception {
        var source = sources.saveAndFlush(dev.hidly.javadda.crawl.data.entity.CrawlSource.builder()
                .companyId("test-source").kind(dev.hidly.javadda.crawl.data.enums.CrawlKind.GREENHOUSE)
                .target("test-board").enabled(true).lastAdded(3).build());
        mvc.perform(patch("/api/v1/admin/manage/sources/" + source.getId()).with(user("operator").roles("ADMIN"))
                .contentType("application/json").content("{\"enabled\":false}"))
                .andExpect(status().isOk());
        sources.updateResult(source.getId(), java.time.LocalDateTime.now(), 7, "테스트 오류");
        em.clear();
        var saved = sources.findById(source.getId()).orElseThrow();
        assertFalse(saved.isEnabled());
        assertEquals(7, saved.getLastAdded());
        assertEquals("테스트 오류", saved.getLastError());
        mvc.perform(patch("/api/v1/admin/manage/sources/" + source.getId()).with(user("operator").roles("ADMIN"))
                .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test void postingEditClosesWithoutDeletingReportsAndRejectsUnsafeUrl() throws Exception {
        var company = companies.saveAndFlush(dev.hidly.javadda.company.data.entity.Company.builder()
                .id("test-" + UUID.randomUUID()).name("테스트 기업").initial("T").industry("IT")
                .site("https://example.com").displayOrder(9999).build());
        JobPosting posting = postings.saveAndFlush(JobPosting.builder().id("test-" + UUID.randomUUID())
                .company(company).title("테스트 공고").family(dev.hidly.javadda.posting.data.enums.JobFamily.BACKEND)
                .career(dev.hidly.javadda.posting.data.enums.CareerLevel.ENTRY).location("서울")
                .postedAt(java.time.LocalDateTime.now()).summary("테스트 요약")
                .source(dev.hidly.javadda.posting.data.enums.PostingSource.COMPANY).url("https://example.com").build());
        String path = "/api/v1/admin/manage/postings/" + posting.getId();
        String body = """
                {"title":"수정한 공고", "family":"backend", "career":"entry", "location":"서울",
                 "deadline":null, "required":["Java"], "preferred":[], "summary":"수정 요약",
                 "url":"https://example.com/jobs", "closed":true}
                """;
        mvc.perform(put(path).with(user("operator").roles("ADMIN")).contentType("application/json").content(body)).andExpect(status().isOk());
        assertNotNull(postings.findById(posting.getId()).orElseThrow().getClosedAt());
        assertEquals("수정한 공고", posting.getTitle());
        mvc.perform(put(path).with(user("operator").roles("ADMIN")).contentType("application/json").content(body.replace("https://example.com/jobs", "javascript:alert(1)")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(path).with(user("operator").roles("ADMIN")).contentType("application/json").content(body.replace("수정한 공고", " ")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(path).with(user("operator").roles("ADMIN")).contentType("application/json").content(body.replace("\"closed\":true", "\"closed\":false"))).andExpect(status().isOk());
        assertNull(posting.getClosedAt());
    }
}
