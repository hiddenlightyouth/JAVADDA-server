package dev.hidly.javadda.user.data.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 프론트엔드 `auth.ts`의 Me예요. 카카오 로그인은 아직 없어서 kakao는 늘 false예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponseDto {
    private Long id;
    private String email;
    private String name;
    /** USER, ADMIN */
    private String role;
    private LocalDateTime registeredAt;
    /** 이메일과 비밀번호로 로그인할 수 있는지. GitHub로만 가입했으면 false예요. */
    private boolean passwordSet;
    private boolean github;
    /** 연결한 GitHub 아이디. 연결하지 않았으면 null이에요. */
    private String githubLogin;
    private boolean kakao;
    /** 관리자가 비밀번호를 초기화해서 새 비밀번호로 바꿔야 해요. */
    private boolean passwordChangeRequired;
}
