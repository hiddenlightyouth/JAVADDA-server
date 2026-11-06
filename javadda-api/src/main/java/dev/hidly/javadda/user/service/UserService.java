package dev.hidly.javadda.user.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.SliceResponseDto;
import dev.hidly.javadda.user.data.dto.response.LoginHistoryResponseDto;
import dev.hidly.javadda.user.data.dto.response.UserResponseDto;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.repository.LoginHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {
    private final AuthService authService;
    private final LoginHistoryRepository loginHistoryRepository;

    /** 로그인 기록을 한 쪽에 이만큼까지 돌려줘요. */
    private static final int MAX_PAGE_SIZE = 50;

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
                        .passwordSet(!user.isSocialOnly())
                        .github(user.getGithubId() != null)
                        .githubLogin(user.getGithubLogin())
                        .kakao(false)
                        .passwordChangeRequired(user.isPasswordChangeRequired())
                        .build()
        );
    }

    /** 로그인 기록이에요. 최근 것부터 한 쪽씩이고, 지금 쓰는 기기의 로그인에는 current가 붙어요. */
    @Transactional(readOnly = true)
    public GlobalResponse<SliceResponseDto<LoginHistoryResponseDto>> getLoginHistory(String email, String bearerToken, int page, int size) {
        User user = authService.getUserEntity(email);
        String current = authService.currentSessionId(bearerToken);
        PageRequest request = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE));
        return GlobalResponse.ok(SliceResponseDto.of(loginHistoryRepository.findAllByUserOrderByLoggedInAtDescIdDesc(user, request),
                history -> LoginHistoryResponseDto.of(history, current)));
    }
}
