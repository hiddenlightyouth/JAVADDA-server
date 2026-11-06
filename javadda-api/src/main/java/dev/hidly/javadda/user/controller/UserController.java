package dev.hidly.javadda.user.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.SliceResponseDto;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.user.data.dto.response.LoginHistoryResponseDto;
import dev.hidly.javadda.user.data.dto.response.UserResponseDto;
import dev.hidly.javadda.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import dev.hidly.javadda.user.data.dto.request.PasswordChangeRequestDto;
import dev.hidly.javadda.user.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final AuthService authService;

    @GetMapping("/me")
    @Operation(summary = "내 정보 조회")
    public GlobalResponse<UserResponseDto> getMe() {
        return userService.getMe(SecurityUtil.getUsername());
    }

    @GetMapping("/me/login-history")
    @Operation(summary = "내 로그인 기록 (최근 것부터, 한 쪽씩)")
    public GlobalResponse<SliceResponseDto<LoginHistoryResponseDto>> getLoginHistory(@RequestHeader(HttpHeaders.AUTHORIZATION) String bearerToken,
                                                                                    @RequestParam(defaultValue = "0") int page,
                                                                                    @RequestParam(defaultValue = "20") int size) {
        return userService.getLoginHistory(SecurityUtil.getUsername(), bearerToken, page, size);
    }

    @PutMapping("/me/password")
    @Operation(summary = "내 비밀번호 바꾸기 (다른 기기는 로그아웃)")
    public GlobalResponse<Void> changePassword(@RequestHeader(HttpHeaders.AUTHORIZATION) String bearerToken,
                                               @Valid @RequestBody PasswordChangeRequestDto request) {
        return authService.changePassword(SecurityUtil.getUsername(), bearerToken, request);
    }
}
