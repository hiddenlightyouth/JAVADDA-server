package dev.hidly.javadda.user.data.dto.request;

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
public class AppTokenRequestDto {
    @NotBlank
    @Size(max = 128)
    private String code;

    /** 앱이 처음에 만들어 두었던 원래 값이에요. 이 값의 SHA-256이 코드를 만들 때 받은 challenge와 같아야 해요. */
    @NotBlank
    @Size(max = 256)
    private String verifier;

    @Size(max = 100)
    private String deviceName;
}
