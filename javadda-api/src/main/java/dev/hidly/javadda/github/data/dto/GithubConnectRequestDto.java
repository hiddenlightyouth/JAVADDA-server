package dev.hidly.javadda.github.data.dto;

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
public class GithubConnectRequestDto {
    /** GitHub가 돌려준 인가 코드 */
    @NotBlank
    @Size(max = 200)
    private String code;

    /** 화면이 GitHub에 보낸 돌아올 주소. 인가 코드를 바꿀 때 같은 값을 보내야 해요. */
    @NotBlank
    @Size(max = 500)
    private String redirectUri;
}
