package dev.hidly.javadda.user.data.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 프론트엔드 `auth.ts`의 Me 중 이 서버가 아는 값이에요. 소셜 계정 연결 값은 아직 없어요. */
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
    private boolean passwordSet;
}
