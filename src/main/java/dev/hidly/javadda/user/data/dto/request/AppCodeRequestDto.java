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
public class AppCodeRequestDto {
    /** 앱이 만든 verifier를 SHA-256으로 바꾸고 base64url(패딩 없이)로 적은 값이에요. */
    @NotBlank
    @Size(max = 128)
    private String challenge;
}
