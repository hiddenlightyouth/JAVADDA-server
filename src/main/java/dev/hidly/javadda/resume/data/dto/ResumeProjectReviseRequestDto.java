package dev.hidly.javadda.resume.data.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProjectReviseRequestDto {
    /** 고칠 문제 해결 경험의 순서(0부터). add면 비워요. */
    @Min(0)
    private Integer problem;

    /** shorter, concrete, numbers, rewrite, another, add */
    @NotBlank
    @Pattern(regexp = "shorter|concrete|numbers|rewrite|another|add")
    private String revision;
}
