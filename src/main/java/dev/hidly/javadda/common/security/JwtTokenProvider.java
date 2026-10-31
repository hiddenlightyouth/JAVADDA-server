package dev.hidly.javadda.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import dev.hidly.javadda.common.redis.RedisService;
import dev.hidly.javadda.user.data.enums.UserRole;
import dev.hidly.javadda.user.data.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@Slf4j
public class JwtTokenProvider {
    public static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private static final String REFRESH_KEY_PREFIX = "refresh:";
    private static final String BLACKLIST_KEY_PREFIX = "blacklist:";
    private static final String BLACKLIST_VALUE = "logout";
    /** 토큰이 어느 로그인(기기)의 것인지 담는 클레임이에요. 세션을 지우면 이 아이디를 가진 토큰이 막혀요. */
    private static final String SESSION_CLAIM = "sid";

    private final SecretKey key;
    private final RedisService redisService;
    private final UserRepository userRepository;
    private final SessionStore sessionStore;

    // AT 만료 시간
    @Value("${jwt.access-token.expire-time}")
    private long ACCESS_TOKEN_EXPIRE_TIME;

    // RT 만료 시간
    @Value("${jwt.refresh-token.expire-time}")
    private long REFRESH_TOKEN_EXPIRE_TIME;

    public JwtTokenProvider(@Value("${jwt.secret}") String secretKey,
                            RedisService redisService,
                            UserRepository userRepository,
                            SessionStore sessionStore) {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.redisService = redisService;
        this.userRepository = userRepository;
        this.sessionStore = sessionStore;
    }

    private String createToken(String email, String authorities, Date expireDate, String sessionId) {
        log.info("[createToken] 새 JWT 발급 됨: {}", email);
        // 토큰마다 아이디(jti)를 붙여서, 같은 1초 안에 두 번 발급해도 토큰이 같아지지 않아요.
        JwtBuilder builder = Jwts.builder()
                .subject(email)
                .id(UUID.randomUUID().toString())
                .claim(SESSION_CLAIM, sessionId)
                .expiration(expireDate)
                .signWith(key, Jwts.SIG.HS256);

        if (authorities != null && !authorities.isEmpty()) {
            builder.claim("authorities", authorities);
        }

        return builder.compact();
    }

    /**
     * 세션(로그인한 기기) 하나의 토큰을 만들어요. Refresh Token은 부른 쪽이 세션에 저장해요(`SessionStore`).
     */
    public AuthenticationToken generateToken(Authentication authentication, String sessionId) {
        String username = authentication.getName();

        log.info("[generateToken] 새 JWT 발급 시도: {}", username);

        String authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));

        long now = (new Date()).getTime();

        String accessToken = createToken(username, authorities, new Date(now + ACCESS_TOKEN_EXPIRE_TIME), sessionId);
        String refreshToken = createToken(username, null, new Date(now + REFRESH_TOKEN_EXPIRE_TIME), sessionId);

        return AuthenticationToken.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    public String resolveToken(String bearerToken) {
        if (bearerToken != null && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }
        return null;
    }

    /** Refresh Token이 살아 있는 시간이에요. 세션도 이만큼 둬요. */
    public Duration refreshTokenTtl() {
        return Duration.ofMillis(REFRESH_TOKEN_EXPIRE_TIME);
    }

    /** 토큰의 세션 아이디예요. 세션을 쓰기 전에 발급한 토큰이면 null이에요. */
    public String getSessionId(String token) {
        Object value = parseClaims(token).get(SESSION_CLAIM);
        return value == null ? null : value.toString();
    }

    /** 토큰을 남은 시간 동안 블랙리스트에 둬요. 로그아웃과 다른 기기 로그아웃에서 써요. */
    public void blacklist(String token) {
        blacklistToken(token, "Token", getUsername(token));
    }

    /** 세션을 쓰기 전의 계정당 하나짜리 Refresh Token을 지워요. 예전 토큰으로 재발급하면 세션으로 옮긴 뒤에 불러요. */
    public void deleteLegacyRefreshToken(String username) {
        redisService.deleteValues(REFRESH_KEY_PREFIX + username);
    }

    /** 세션을 쓰기 전에 발급한 토큰의 로그아웃이에요. 계정당 하나짜리 Refresh Token과 Access Token을 막아요. */
    public void invalidateToken(String accessToken) {
        String username = parseClaims(accessToken).getSubject();

        Object storedRefreshToken = redisService.getValues(REFRESH_KEY_PREFIX + username);
        if (storedRefreshToken != null) {
            blacklistToken(storedRefreshToken.toString(), "Refresh Token", username);
            redisService.deleteValues(REFRESH_KEY_PREFIX + username);
            log.info("[invalidateToken] 저장된 Refresh Token이 Redis에서 삭제 됨: {}", username);
        }

        blacklistToken(accessToken, "Access Token", username);
    }

    private void blacklistToken(String token, String tokenName, String username) {
        long remainingTime = parseClaims(token).getExpiration().getTime() - System.currentTimeMillis();

        if (remainingTime <= 0) {
            log.info("[blacklistToken] 이미 만료된 {}이라 블랙리스트 등록 생략: {}", tokenName, username);
            return;
        }

        redisService.setValues(BLACKLIST_KEY_PREFIX + token, BLACKLIST_VALUE, Duration.ofMillis(remainingTime));
        log.info("[blacklistToken] {}이 블랙리스트에 등록 됨: {} (남은 시간: {}ms)", tokenName, username, remainingTime);
    }

    public String getUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isStoredRefreshToken(String username, String refreshToken) {
        Object storedRefreshToken = redisService.getValues(REFRESH_KEY_PREFIX + username);
        return storedRefreshToken != null && storedRefreshToken.toString().equals(refreshToken);
    }

    public boolean isBlacklisted(String token) {
        return redisService.hasKey(BLACKLIST_KEY_PREFIX + token);
    }

    public Authentication getAuthentication(String accessToken) {
        Claims claims = parseClaims(accessToken);
        Object authClaim = claims.get("authorities");

        Collection<? extends GrantedAuthority> authorities;

        if (authClaim == null || authClaim.toString().isEmpty()) {
            String role = userRepository.findByEmail(claims.getSubject())
                    .map(user -> user.getRole().getValue())
                    .orElse(UserRole.USER.getValue());
            authorities = List.of(new SimpleGrantedAuthority(role));
        } else {
            authorities = Arrays.stream(authClaim.toString().split(","))
                    .map(SimpleGrantedAuthority::new)
                    .collect(Collectors.toList());
        }

        UserDetails principal = new org.springframework.security.core.userdetails.User(claims.getSubject(),
                "", authorities);
        return new UsernamePasswordAuthenticationToken(principal, "", authorities);
    }

    private Claims parseClaims(String accessToken) {
        try {
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(accessToken)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            return e.getClaims();
        }
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token);

            if (isBlacklisted(token)) {
                log.warn("[validateToken] 로그아웃 처리된 JWT 인증 요청");
                return false;
            }

            // 다른 기기에서 로그아웃시킨 세션의 토큰은 남은 시간과 상관없이 바로 막아요.
            String sessionId = getSessionId(token);
            if (sessionId != null && !sessionStore.exists(sessionId)) {
                log.warn("[validateToken] 끝난 세션의 JWT 인증 요청: {}", sessionId);
                return false;
            }

            return true;
        } catch (SignatureException | MalformedJwtException e) {
            log.warn("[validateToken] 유효하지 않은 JWT 서명 요청: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            log.warn("[validateToken] 만료된 JWT 인증 요청: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            log.warn("[validateToken] 지원되지 않는 JWT 인증 요청: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.warn("[validateToken] JWT가 제출되지 않음: {}", e.getMessage());
        }
        return false;
    }
}
