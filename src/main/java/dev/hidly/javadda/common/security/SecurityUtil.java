package dev.hidly.javadda.common.security;

import dev.hidly.javadda.common.security.exception.AuthenticationInfoException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public class SecurityUtil {
    public static String getUsername() {
        return findUsername().orElseThrow(AuthenticationInfoException::new);
    }

    /** 로그인하지 않아도 여는 API에서 써요. 로그인했으면 이메일을, 아니면 빈 값을 돌려줘요. */
    public static Optional<String> findUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            return Optional.empty();
        }
        return Optional.of(authentication.getName());
    }
}
