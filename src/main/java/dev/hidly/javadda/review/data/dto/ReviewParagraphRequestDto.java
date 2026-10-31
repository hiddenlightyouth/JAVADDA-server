package dev.hidly.javadda.review.data.dto;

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
public class ReviewParagraphRequestDto {
    /** 사용자가 앱 안에서 고쳐 쓴 문단이에요. */
    @NotBlank
    @Size(max = 2000)
    private String text;
}
