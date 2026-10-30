package dev.hidly.javadda.user.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.user.data.dto.response.UserResponseDto;
import dev.hidly.javadda.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @GetMapping("/me")
    @Operation(summary = "내 정보 조회")
    public GlobalResponse<UserResponseDto> getMe() {
        return userService.getMe(SecurityUtil.getUsername());
    }
}
