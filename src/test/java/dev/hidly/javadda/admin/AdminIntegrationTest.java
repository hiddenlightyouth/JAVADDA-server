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
