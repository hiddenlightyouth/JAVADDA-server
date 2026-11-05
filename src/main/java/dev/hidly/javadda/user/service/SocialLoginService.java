package dev.hidly.javadda.user.service;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.web.ClientInfo;
import dev.hidly.javadda.user.data.dto.request.SocialSignInRequestDto;
import dev.hidly.javadda.user.data.dto.response.TokenResponseDto;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.exception.SocialLoginException;
import dev.hidly.javadda.user.data.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * GitHub로 로그인하고, 내 계정에 GitHub를 연결하거나 끊어요.
 * 처음 오는 GitHub 계정은 인증된 대표 이메일로 가입시켜요. 그 이메일로 이미 이메일 가입한 계정이 있으면 합치지 않고 C4096으로 막아요.
 * 이메일 가입은 이메일을 인증하지 않아서, 남이 먼저 가입해 둔 계정에 GitHub 주인이 들어가게 되는 일을 막으려는 거예요.
 * 그 사람은 이메일로 로그인한 뒤 내 정보에서 연결해요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialLoginService {
    private static final String GITHUB = "github";
    private static final int NAME_MAX = 100;

    private final GithubLoginClient github;
    private final UserRepository users;
    private final AuthService auth;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public GlobalResponse<TokenResponseDto> signIn(String provider, SocialSignInRequestDto request, ClientInfo client) {
        GithubLoginClient.Identity identity = identify(provider, request);
        User user = users.findByGithubId(identity.id()).orElse(null);
        if (user == null) {
            if (identity.email() == null) throw new SocialLoginException(ErrorCode.SOCIAL_EMAIL_MISSING);
            if (users.findByEmail(identity.email()).isPresent()) {
                log.warn("[signIn] 이메일로 가입한 계정이 있는 GitHub 로그인: {}", identity.email());
                throw new SocialLoginException(ErrorCode.SOCIAL_EMAIL_REGISTERED);
            }
            user = users.save(User.builder()
                    .email(identity.email())
                    .name(cut(identity.name()))
                    .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                    .socialOnly(true)
                    .registeredAt(LocalDateTime.now())
                    .modifiedAt(LocalDateTime.now())
                    .build());
            log.info("[signIn] GitHub 계정으로 새 사용자 등록: {}", user.getEmail());
        }
        user.setGithubId(identity.id());
        user.setGithubLogin(identity.login());
        return auth.login(user, request.deviceName(), client);
    }

    @Transactional
    public GlobalResponse<Void> link(String email, String provider, SocialSignInRequestDto request) {
        User user = auth.getUserEntity(email);
        GithubLoginClient.Identity identity = identify(provider, request);
        users.findByGithubId(identity.id()).filter(owner -> !owner.getId().equals(user.getId())).ifPresent(owner -> {
            log.warn("[link] 다른 계정에 연결된 GitHub 연결 시도: {}", email);
            throw new SocialLoginException(ErrorCode.SOCIAL_ALREADY_LINKED);
        });
        user.setGithubId(identity.id());
        user.setGithubLogin(identity.login());
        log.info("[link] GitHub 계정 연결: {}", email);
        return GlobalResponse.ok();
    }

    /** 연결을 끊어요. GitHub로만 가입해서 비밀번호가 없으면, 로그인할 방법이 없어져서 끊을 수 없어요. */
    @Transactional
    public GlobalResponse<Void> unlink(String email, String provider) {
        supported(provider);
        User user = auth.getUserEntity(email);
        if (user.isSocialOnly()) throw new SocialLoginException(ErrorCode.SOCIAL_UNLINK_LAST);
        user.setGithubId(null);
        user.setGithubLogin(null);
        log.info("[unlink] GitHub 계정 연결 해제: {}", email);
        return GlobalResponse.ok();
    }

    private GithubLoginClient.Identity identify(String provider, SocialSignInRequestDto request) {
        supported(provider);
        if (!github.enabled()) throw new SocialLoginException(ErrorCode.SOCIAL_LOGIN_DISABLED);
        return github.identify(request.code(), request.redirectUri())
                .orElseThrow(() -> new SocialLoginException(ErrorCode.SOCIAL_LOGIN_FAILED));
    }

    private static void supported(String provider) {
        if (!GITHUB.equalsIgnoreCase(provider)) throw new SocialLoginException(ErrorCode.SOCIAL_LOGIN_DISABLED);
    }

    private static String cut(String name) {
        String value = name == null || name.isBlank() ? "GitHub 사용자" : name.strip();
        return value.length() > NAME_MAX ? value.substring(0, NAME_MAX) : value;
    }
}
