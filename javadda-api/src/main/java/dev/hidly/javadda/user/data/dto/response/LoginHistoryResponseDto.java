package dev.hidly.javadda.user.data.dto.response;

import dev.hidly.javadda.user.data.entity.LoginHistory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 로그인 기록 한 줄이에요. current는 지금 쓰는 기기의 로그인인지예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginHistoryResponseDto {
    private Long id;
    private String deviceName;
    private String userAgent;
    private String ipAddress;
    private LocalDateTime loggedInAt;
    private boolean current;

    public static LoginHistoryResponseDto of(LoginHistory history, String currentSessionId) {
        return LoginHistoryResponseDto.builder()
                .id(history.getId())
                .deviceName(history.getDeviceName())
                .userAgent(history.getUserAgent())
                .ipAddress(history.getIpAddress())
                .loggedInAt(history.getLoggedInAt())
                .current(history.getSessionId().equals(currentSessionId))
                .build();
    }
}
