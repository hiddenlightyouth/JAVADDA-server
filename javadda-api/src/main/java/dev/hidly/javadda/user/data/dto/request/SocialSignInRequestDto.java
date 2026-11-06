package dev.hidly.javadda.user.data.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 소셜 서비스에서 받은 코드와, 그때 보낸 돌아올 주소예요. deviceName은 로그인할 때만 써요. */
public record SocialSignInRequestDto(@NotBlank @Size(max = 500) String code,
                                     @NotBlank @Size(max = 500) String redirectUri,
                                     @Size(max = 100) String deviceName) {}
