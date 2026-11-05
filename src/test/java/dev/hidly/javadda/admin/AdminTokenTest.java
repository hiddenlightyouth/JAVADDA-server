package dev.hidly.javadda.admin;

import dev.hidly.javadda.common.redis.RedisService;
import dev.hidly.javadda.common.security.JwtTokenProvider;
import dev.hidly.javadda.common.security.SessionStore;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.enums.UserRole;
import dev.hidly.javadda.user.data.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminTokenTest {
    @Test void oldAdminClaimCannotKeepAdminAccessAfterDemotion() {
        var redis = mock(RedisService.class);
        var users = mock(UserRepository.class);
        var sessions = mock(SessionStore.class);
        var provider = new JwtTokenProvider(Base64.getEncoder().encodeToString(new byte[64]), redis, users, sessions);
        ReflectionTestUtils.setField(provider, "ACCESS_TOKEN_EXPIRE_TIME", 60000L);
        ReflectionTestUtils.setField(provider, "REFRESH_TOKEN_EXPIRE_TIME", 120000L);
        var admin = new UsernamePasswordAuthenticationToken("admin@example.com", "", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        String token = provider.generateToken(admin, "session-id").getAccessToken();
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.of(User.builder().email("admin@example.com").role(UserRole.USER).build()));
        var authentication = provider.getAuthentication(token);
        assertEquals(List.of(new SimpleGrantedAuthority("ROLE_USER")), List.copyOf(authentication.getAuthorities()));
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.empty());
        assertNull(provider.getAuthentication(token));
        when(sessions.exists("session-id")).thenReturn(false);
        assertFalse(provider.validateToken(token));
    }
}
