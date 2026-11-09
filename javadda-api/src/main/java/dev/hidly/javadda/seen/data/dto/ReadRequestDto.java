package dev.hidly.javadda.seen.data.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 읽은 것으로 적을 키예요. 하나를 열었을 때는 하나, 로그인하며 이 기기에 쌓인 것을 올릴 때는 여러 개예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadRequestDto {
    @NotEmpty
    @Size(max = 1000)
    private List<@NotBlank @Size(max = 700) String> keys;
}
