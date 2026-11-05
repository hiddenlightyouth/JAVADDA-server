package dev.hidly.javadda.user;

import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.enums.UserRole;
import dev.hidly.javadda.user.data.repository.UserRepository;
import dev.hidly.javadda.user.service.GithubLoginClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** GitHub로 로그인, 가입, 연결, 해제예요. GitHub 응답은 흉내 내요. */
@SpringBootTest(properties = {"crawl.enabled=false", "crawl.on-startup=false"})
@AutoConfigureMockMvc
@Transactional
class GithubLoginTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @MockitoBean GithubLoginClient github;

    private static final String BODY = "{\"code\":\"abc\",\"redirectUri\":\"https://javadda.hidly.dev/auth/github/callback\",\"deviceName\":\"테스트\"}";

    private long ghId() { return Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000L) + 1; }

    private void identity(String code, long id, String email) {
        when(github.enabled()).thenReturn(true);
        when(github.identify(eq(code), any())).thenReturn(Optional.of(new GithubLoginClient.Identity(id, "octo" + id, "옥토", email)));
    }

    @Test void firstLoginSignsUpAndSecondLoginFindsSameUser() throws Exception {
        long id = ghId();
        String email = "gh-" + id + "@example.com";
        identity("abc", id, email);
        mvc.perform(post("/api/v1/auth/social/github").contentType("application/json").content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.accessToken").isString()).andExpect(jsonPath("$.data.email").value(email));
        User created = users.findByGithubId(id).orElseThrow();
        assertTrue(created.isSocialOnly());
        mvc.perform(post("/api/v1/auth/social/github").contentType("application/json").content(BODY)).andExpect(status().isOk());
        assertEquals(1, users.findAll().stream().filter(u -> email.equals(u.getEmail())).count());
        mvc.perform(get("/api/v1/users/me").with(user(email).roles("USER")))
                .andExpect(jsonPath("$.data.github").value(true)).andExpect(jsonPath("$.data.githubLogin").value("octo" + id))
                .andExpect(jsonPath("$.data.passwordSet").value(false));
        mvc.perform(delete("/api/v1/auth/social/github/link").with(user(email).roles("USER")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("C4098"));
    }

    @Test void refusesEmailAccountsAndMissingEmailAndDisabledOrUnknownProvider() throws Exception {
        User existing = users.save(User.builder().email("mail-" + UUID.randomUUID() + "@example.com").name("메일").password("x").role(UserRole.USER).build());
        identity("abc", ghId(), existing.getEmail());
        mvc.perform(post("/api/v1/auth/social/github").contentType("application/json").content(BODY))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("C4096"));
        assertNull(users.findById(existing.getId()).orElseThrow().getGithubId());

        identity("abc", ghId(), null);
        mvc.perform(post("/api/v1/auth/social/github").contentType("application/json").content(BODY))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("C4016"));

        when(github.identify(any(), any())).thenReturn(Optional.empty());
        mvc.perform(post("/api/v1/auth/social/github").contentType("application/json").content(BODY))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error.code").value("C4018"));

        mvc.perform(post("/api/v1/auth/social/kakao").contentType("application/json").content(BODY))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("C4006"));
        when(github.enabled()).thenReturn(false);
        mvc.perform(post("/api/v1/auth/social/github").contentType("application/json").content(BODY))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("C4006"));
    }

    @Test void linkAndUnlinkForEmailAccounts() throws Exception {
        User me = users.save(User.builder().email("link-" + UUID.randomUUID() + "@example.com").name("연결").password("x").role(UserRole.USER).build());
        long id = ghId();
        identity("abc", id, "other-" + id + "@example.com");
        mvc.perform(post("/api/v1/auth/social/github/link").contentType("application/json").content(BODY)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/social/github/link").with(user(me.getEmail()).roles("USER")).contentType("application/json").content(BODY))
                .andExpect(status().isOk());
        assertEquals(id, users.findById(me.getId()).orElseThrow().getGithubId());

        User other = users.save(User.builder().email("other-" + UUID.randomUUID() + "@example.com").name("다른").password("x").role(UserRole.USER).build());
        mvc.perform(post("/api/v1/auth/social/github/link").with(user(other.getEmail()).roles("USER")).contentType("application/json").content(BODY))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("C4097"));

        mvc.perform(post("/api/v1/auth/social/github").contentType("application/json").content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value(me.getEmail()));
        mvc.perform(delete("/api/v1/auth/social/github/link").with(user(me.getEmail()).roles("USER"))).andExpect(status().isOk());
        assertNull(users.findById(me.getId()).orElseThrow().getGithubId());
    }

    @Test void configShowsClientIdOnlyWhenEnabled() throws Exception {
        when(github.enabled()).thenReturn(true);
        when(github.clientId()).thenReturn("Iv1.test");
        mvc.perform(get("/api/v1/config")).andExpect(jsonPath("$.data.githubClientId").value("Iv1.test")).andExpect(jsonPath("$.data.socialUnlink").value(true));
        when(github.enabled()).thenReturn(false);
        mvc.perform(get("/api/v1/config")).andExpect(jsonPath("$.data.githubClientId").doesNotExist());
    }
}
