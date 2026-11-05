package dev.hidly.javadda.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.common.web.ClientInfo;
import dev.hidly.javadda.user.data.dto.request.AppCodeRequestDto;
import dev.hidly.javadda.user.data.dto.request.AppTokenRequestDto;
import dev.hidly.javadda.user.data.dto.request.ReissueRequestDto;
import dev.hidly.javadda.user.data.dto.request.SignInRequestDto;
import dev.hidly.javadda.user.data.dto.request.SignUpRequestDto;
import dev.hidly.javadda.user.data.dto.request.SocialSignInRequestDto;
import dev.hidly.javadda.user.service.SocialLoginService;
import dev.hidly.javadda.user.data.dto.response.AppCodeResponseDto;
import dev.hidly.javadda.user.data.dto.response.SessionResponseDto;
import dev.hidly.javadda.user.data.dto.response.TokenResponseDto;
import dev.hidly.javadda.user.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final SocialLoginService socialLoginService;

    @PostMapping("/social/{provider}")
    @Operation(summary = "소셜 계정(GitHub)으로 로그인. 처음이면 가입까지 돼요")
    public GlobalResponse<TokenResponseDto> socialSignIn(@PathVariable String provider, @Valid @RequestBody SocialSignInRequestDto body, HttpServletRequest request) {
        return socialLoginService.signIn(provider, body, ClientInfo.from(request));
    }

    @PostMapping("/social/{provider}/link")
    @Operation(summary = "로그인한 내 계정에 소셜 계정 연결")
    public GlobalResponse<Void> linkSocial(@PathVariable String provider, @Valid @RequestBody SocialSignInRequestDto body) {
        return socialLoginService.link(SecurityUtil.getUsername(), provider, body);
    }

    @DeleteMapping("/social/{provider}/link")
    @Operation(summary = "내 계정의 소셜 계정 연결 해제")
    public GlobalResponse<Void> unlinkSocial(@PathVariable String provider) {
        return socialLoginService.unlink(SecurityUtil.getUsername(), provider);
    }

    @PostMapping("/signup")
    @Operation(summary = "사용자 회원가입")
    public GlobalResponse<TokenResponseDto> signUp(@Valid @RequestBody SignUpRequestDto signUpRequestDto, HttpServletRequest request) {
        return authService.signUp(signUpRequestDto, ClientInfo.from(request));
    }

    @PostMapping("/signin")
    @Operation(summary = "사용자 로그인")
    public GlobalResponse<TokenResponseDto> signIn(@Valid @RequestBody SignInRequestDto signInRequestDto, HttpServletRequest request) {
        return authService.signIn(signInRequestDto, ClientInfo.from(request));
    }

    @PostMapping("/reissue")
    @Operation(summary = "Refresh Token으로 토큰 재발급")
    public GlobalResponse<TokenResponseDto> reissue(@Valid @RequestBody ReissueRequestDto reissueRequestDto, HttpServletRequest request) {
        return authService.reissue(reissueRequestDto, ClientInfo.from(request));
    }

    @PostMapping("/app/code")
    @Operation(summary = "macOS 앱으로 로그인을 넘길 일회용 코드 만들기")
    public GlobalResponse<AppCodeResponseDto> createAppCode(@Valid @RequestBody AppCodeRequestDto appCodeRequestDto) {
        return authService.createAppCode(SecurityUtil.getUsername(), appCodeRequestDto);
    }

    @PostMapping("/app/token")
    @Operation(summary = "일회용 코드와 verifier로 macOS 앱 로그인")
    public GlobalResponse<TokenResponseDto> signInWithAppCode(@Valid @RequestBody AppTokenRequestDto appTokenRequestDto, HttpServletRequest request) {
        return authService.signInWithAppCode(appTokenRequestDto, ClientInfo.from(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "사용자 로그아웃")
    public GlobalResponse<Void> logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String bearerToken) {
        return authService.logout(bearerToken);
    }

    @GetMapping("/sessions")
    @Operation(summary = "로그인한 기기 목록 (지금 쓰는 기기가 맨 앞)")
    public GlobalResponse<List<SessionResponseDto>> getSessions(@RequestHeader(HttpHeaders.AUTHORIZATION) String bearerToken) {
        return authService.getSessions(SecurityUtil.getUsername(), bearerToken);
    }

    @DeleteMapping("/sessions/{sessionId}")
    @Operation(summary = "다른 기기 로그아웃시키기")
    public GlobalResponse<Void> revokeSession(@PathVariable String sessionId) {
        return authService.revokeSession(SecurityUtil.getUsername(), sessionId);
    }
}
