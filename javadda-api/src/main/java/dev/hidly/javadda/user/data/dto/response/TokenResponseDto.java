package dev.hidly.javadda.user.data.dto.response;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenResponseDto {
    private String accessToken;
    private String refreshToken;
    private String email;
    private String name;
    /** 관리자가 초기화한 임시 비밀번호로 로그인했어요. 화면은 새 비밀번호를 정하기 전까지 다른 화면을 열지 않아요. */
    private boolean passwordChangeRequired;
}
