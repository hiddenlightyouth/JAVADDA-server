package dev.hidly.javadda.user.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.user.data.dto.response.UserResponseDto;
import dev.hidly.javadda.user.data.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {
    private final AuthService authService;

    @Transactional(readOnly = true)
    public GlobalResponse<UserResponseDto> getMe(String email) {
        User user = authService.getUserEntity(email);

        return GlobalResponse.ok(
                UserResponseDto.builder()
                        .id(user.getId())
                        .email(user.getEmail())
                        .name(user.getName())
                        .role(user.getRole().name())
                        .registeredAt(user.getRegisteredAt())
                        .passwordSet(true)
                        .build()
        );
    }
}
