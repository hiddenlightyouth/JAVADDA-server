package dev.hidly.javadda.user;

import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.repository.UserRepository;
import dev.hidly.javadda.common.security.JwtTokenProvider;
import dev.hidly.javadda.common.security.SessionStore;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 내 비밀번호 바꾸기, 초기화된 계정의 표시, 정지된 계정의 로그인이에요. */
@SpringBootTest(properties = {"crawl.enabled=false", "crawl.on-startup=false"})
@AutoConfigureMockMvc
@Transactional
class PasswordAndSuspensionTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwordEncoder;
    @MockitoBean SessionStore sessions;
    @MockitoBean JwtTokenProvider tokens;

    private User member(String password, boolean changeRequired) {
        return users.saveAndFlush(User.builder().email("pw-" + UUID.randomUUID() + "@example.com").name("비밀번호")
                .password(passwordEncoder.encode(password)).passwordChangeRequired(changeRequired).build());
    }

    @Test void changePasswordClearsResetFlag() throws Exception {
        User member = member("temp-pass-1234", true);
        mvc.perform(get("/api/v1/users/me").with(user(member.getEmail()).roles("USER")))
                .andExpect(jsonPath("$.data.passwordChangeRequired").value(true));
        mvc.perform(put("/api/v1/users/me/password").with(user(member.getEmail()).roles("USER")).header("Authorization", "Bearer x")
                .contentType("application/json").content("{\"currentPassword\":\"wrong-pass\",\"newPassword\":\"new-pass-5678\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error.code").value("C4012"));
        mvc.perform(put("/api/v1/users/me/password").with(user(member.getEmail()).roles("USER")).header("Authorization", "Bearer x")
                .contentType("application/json").content("{\"currentPassword\":\"temp-pass-1234\",\"newPassword\":\"temp-pass-1234\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("C4008"));
        mvc.perform(put("/api/v1/users/me/password").with(user(member.getEmail()).roles("USER")).header("Authorization", "Bearer x")
                .contentType("application/json").content("{\"currentPassword\":\"temp-pass-1234\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/users/me/password").with(user(member.getEmail()).roles("USER")).header("Authorization", "Bearer x")
                .contentType("application/json").content("{\"currentPassword\":\"temp-pass-1234\",\"newPassword\":\"new-pass-5678\"}"))
                .andExpect(status().isOk());
        User changed = users.findById(member.getId()).orElseThrow();
        assertFalse(changed.isPasswordChangeRequired());
        assertTrue(passwordEncoder.matches("new-pass-5678", changed.getPassword()));
        org.mockito.Mockito.verify(sessions).list(member.getEmail());
    }

    @Test void suspendedMemberCannotSignIn() throws Exception {
        User member = member("right-pass-1234", false);
        member.setSuspendedAt(LocalDateTime.now());
        users.saveAndFlush(member);
        mvc.perform(post("/api/v1/auth/signin").contentType("application/json")
                        .content("{\"email\":\"" + member.getEmail() + "\",\"password\":\"wrong-pass-1234\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/signin").contentType("application/json")
                        .content("{\"email\":\"" + member.getEmail() + "\",\"password\":\"right-pass-1234\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("C4034"));
    }
}
