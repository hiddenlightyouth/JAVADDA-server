package dev.hidly.javadda.user.data.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignUpRequestDto {
    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String name;

    @NotBlank
    @Size(min = 8, max = 64)
    private String password;

    /** 화면이 붙이는 기기 이름(macOS의 Chrome 등)이에요. 없어도 돼요. 로그인한 기기와 로그인 기록에 보여줘요. */
    @Size(max = 100)
    private String deviceName;
}
