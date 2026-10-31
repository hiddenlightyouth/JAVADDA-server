package dev.hidly.javadda.user.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.AuthenticationToken;
import dev.hidly.javadda.common.security.JwtTokenProvider;
import dev.hidly.javadda.common.security.SessionStore;
import dev.hidly.javadda.common.web.ClientInfo;
import dev.hidly.javadda.common.security.exception.TokenInvalidException;
import dev.hidly.javadda.user.data.dto.request.ReissueRequestDto;
import dev.hidly.javadda.user.data.dto.request.SignInRequestDto;
import dev.hidly.javadda.user.data.dto.request.SignUpRequestDto;
import dev.hidly.javadda.user.data.dto.response.SessionResponseDto;
import dev.hidly.javadda.user.data.dto.response.TokenResponseDto;
import dev.hidly.javadda.user.data.entity.LoginHistory;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.exception.EmailDuplicationException;
import dev.hidly.javadda.user.data.exception.PasswordInvalidException;
import dev.hidly.javadda.user.data.exception.SessionNotFoundException;
import dev.hidly.javadda.user.data.exception.UserNotFoundException;
import dev.hidly.javadda.user.data.repository.LoginHistoryRepository;
import dev.hidly.javadda.user.data.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final SessionStore sessionStore;
    private final LoginHistoryRepository loginHistoryRepository;

    @Transactional(readOnly = true)
    public User getUserEntity(String email) {
        log.info("[getUserEntity] 사용자 조회 시도: {}", email);
        return userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.error("[getUserEntity] 사용자 조회 실패: {}", email);
                    return new UserNotFoundException();
                });
    }

    private void validatePassword(String originalPassword, String password) {
        if(!passwordEncoder.matches(originalPassword, password)) {
            throw new PasswordInvalidException();
        }
    }

    private Authentication createAuthentication(User user) {
        List<SimpleGrantedAuthority> authorities = Collections.singletonList(
                new SimpleGrantedAuthority(user.getRole().getValue())
        );

        return new UsernamePasswordAuthenticationToken(user.getEmail(), null, authorities);
    }

    private TokenResponseDto createTokenResponse(User user, AuthenticationToken authenticationToken) {
        return TokenResponseDto.builder()
                .accessToken(authenticationToken.getAccessToken())
                .refreshToken(authenticationToken.getRefreshToken())
                .email(user.getEmail())
                .name(user.getName())
                .build();
    }

    /**
     * 새 기기의 로그인이에요. 세션을 만들어 Refresh Token을 그 세션에 두고, 로그인 기록을 남겨요.
     */
    private AuthenticationToken startSession(User user, String deviceName, ClientInfo client) {
        String sessionId = UUID.randomUUID().toString();
        AuthenticationToken tokens = tokenProvider.generateToken(createAuthentication(user), sessionId);
        LocalDateTime now = LocalDateTime.now();
        String device = deviceName == null || deviceName.isBlank() ? null : deviceName.strip();
        sessionStore.save(SessionStore.Session.builder()
                .sid(sessionId)
                .email(user.getEmail())
                .deviceName(device)
                .userAgent(client.userAgent())
                .ipAddress(client.ipAddress())
                .createdAt(now)
                .lastUsedAt(now)
                .refreshToken(tokens.getRefreshToken())
                .build(), tokenProvider.refreshTokenTtl());
        loginHistoryRepository.save(LoginHistory.builder()
                .user(user)
                .sessionId(sessionId)
                .deviceName(device)
                .userAgent(client.userAgent())
                .ipAddress(client.ipAddress())
                .loggedInAt(now)
                .build());
        log.info("[startSession] 새 세션 시작: {} {}", user.getEmail(), sessionId);
        return tokens;
    }

    @Transactional
    public GlobalResponse<TokenResponseDto> signUp(SignUpRequestDto signUpRequestDto, ClientInfo client) {
        User user = User.builder()
                .email(signUpRequestDto.getEmail())
                .name(signUpRequestDto.getName())
                .password(passwordEncoder.encode(signUpRequestDto.getPassword()))
                .registeredAt(LocalDateTime.now())
                .modifiedAt(LocalDateTime.now())
                .build();

        try {
            userRepository.save(user);
            log.info("[signUp] 새로운 사용자 등록: {}", user.getEmail());
        } catch (DataIntegrityViolationException e) {
            log.error("[signUp] 중복된 이메일 주소로 인한 가입 거부: {}", signUpRequestDto.getEmail());
            throw new EmailDuplicationException();
        }

        AuthenticationToken authenticationToken = startSession(user, signUpRequestDto.getDeviceName(), client);

        return GlobalResponse.ok(createTokenResponse(user, authenticationToken));
    }

    @Transactional
    public GlobalResponse<TokenResponseDto> signIn(SignInRequestDto signInRequestDto, ClientInfo client) {
        User user = getUserEntity(signInRequestDto.getEmail());
        validatePassword(signInRequestDto.getPassword(), user.getPassword());

        AuthenticationToken authenticationToken = startSession(user, signInRequestDto.getDeviceName(), client);

        return GlobalResponse.ok(createTokenResponse(user, authenticationToken));
    }

    /**
     * Refresh Token으로 새 토큰을 받아요. 세션의 마지막으로 내준 Refresh Token과 같아야 하고, 새 토큰도 같은 세션이에요.
     * 이미 바꿔 준 옛 Refresh Token이 다시 오면 받지 않아요. 탭 두 개가 동시에 재발급할 때도 생겨서 세션까지 끝내지는 않아요.
     * 세션을 쓰기 전에 발급한 토큰(세션 아이디 없음)은 계정당 하나짜리 Refresh Token과 맞는지 보고, 맞으면 새 세션으로 옮겨요.
     */
    @Transactional
    public GlobalResponse<TokenResponseDto> reissue(ReissueRequestDto reissueRequestDto, ClientInfo client) {
        String refreshToken = reissueRequestDto.getRefreshToken();

        if (!tokenProvider.validateToken(refreshToken)) {
            log.error("[reissue] 유효하지 않은 Refresh Token으로 재발급 시도");
            throw new TokenInvalidException();
        }

        String email = tokenProvider.getUsername(refreshToken);
        String sessionId = tokenProvider.getSessionId(refreshToken);

        if (sessionId == null) {
            if (!tokenProvider.isStoredRefreshToken(email, refreshToken)) {
                log.error("[reissue] 저장된 Refresh Token과 불일치하여 재발급 거부: {}", email);
                throw new TokenInvalidException();
            }
            User user = getUserEntity(email);
            tokenProvider.deleteLegacyRefreshToken(email);
            log.info("[reissue] 예전 토큰을 세션으로 옮김: {}", email);
            return GlobalResponse.ok(createTokenResponse(user, startSession(user, null, client)));
        }

        SessionStore.Session session = sessionStore.find(sessionId).orElseThrow(TokenInvalidException::new);
        if (!session.email().equals(email) || !refreshToken.equals(session.refreshToken())) {
            log.error("[reissue] 세션의 Refresh Token과 불일치하여 재발급 거부: {} {}", email, sessionId);
            throw new TokenInvalidException();
        }

        User user = getUserEntity(email);
        AuthenticationToken authenticationToken = tokenProvider.generateToken(createAuthentication(user), sessionId);
        sessionStore.save(session.toBuilder()
                .lastUsedAt(LocalDateTime.now())
                .ipAddress(client.ipAddress() == null ? session.ipAddress() : client.ipAddress())
                .refreshToken(authenticationToken.getRefreshToken())
                .build(), tokenProvider.refreshTokenTtl());
        log.info("[reissue] 토큰 재발급 완료: {}", email);

        return GlobalResponse.ok(createTokenResponse(user, authenticationToken));
    }

    public GlobalResponse<Void> logout(String bearerToken) {
        String accessToken = tokenProvider.resolveToken(bearerToken);

        if (accessToken == null || !tokenProvider.validateToken(accessToken)) {
            log.error("[logout] 유효하지 않은 Access Token으로 로그아웃 시도");
            throw new TokenInvalidException();
        }

        String sessionId = tokenProvider.getSessionId(accessToken);
        if (sessionId == null) {
            tokenProvider.invalidateToken(accessToken);
        } else {
            // 이 기기의 세션만 끝내요. 다른 기기는 그대로 로그인되어 있어요.
            sessionStore.find(sessionId).ifPresent(sessionStore::delete);
            tokenProvider.blacklist(accessToken);
        }
        log.info("[logout] 로그아웃 처리 완료");

        return GlobalResponse.ok();
    }

    /** 요청의 Access Token이 속한 세션 아이디예요. 지금 쓰는 기기를 알아볼 때 써요. */
    public String currentSessionId(String bearerToken) {
        String accessToken = tokenProvider.resolveToken(bearerToken);
        return accessToken == null ? null : tokenProvider.getSessionId(accessToken);
    }

    /** 로그인한 기기 목록이에요. 지금 쓰는 기기가 맨 앞이고, 나머지는 최근에 쓴 것부터예요. */
    public GlobalResponse<List<SessionResponseDto>> getSessions(String email, String bearerToken) {
        String current = currentSessionId(bearerToken);
        return GlobalResponse.ok(sessionStore.list(email).stream()
                .map(session -> SessionResponseDto.builder()
                        .sessionId(session.sid())
                        .deviceName(session.deviceName())
                        .userAgent(session.userAgent())
                        .createdAt(session.createdAt())
                        .lastUsedAt(session.lastUsedAt())
                        .current(session.sid().equals(current))
                        .build())
                .sorted(Comparator.comparing(SessionResponseDto::isCurrent).reversed()
                        .thenComparing(SessionResponseDto::getLastUsedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList());
    }

    /**
     * 다른 기기를 로그아웃시켜요. 그 세션을 지우면 그 기기의 토큰은 다음 요청부터 막혀요. 남의 세션은 없는 것과 같이 404예요.
     */
    public GlobalResponse<Void> revokeSession(String email, String sessionId) {
        SessionStore.Session session = sessionStore.find(sessionId)
                .filter(item -> Objects.equals(item.email(), email))
                .orElseThrow(SessionNotFoundException::new);
        sessionStore.delete(session);
        if (session.refreshToken() != null) {
            tokenProvider.blacklist(session.refreshToken());
        }
        log.info("[revokeSession] 다른 기기 로그아웃: {} {}", email, sessionId);
        return GlobalResponse.ok();
    }
}
