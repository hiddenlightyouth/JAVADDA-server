package dev.hidly.javadda.resume.data.dto;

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
public class ResumePortfolioReviseRequestDto {
    /** shorter, longer, numbers, formal, list, story, rewrite */
    @NotBlank
    @Pattern(regexp = "shorter|longer|numbers|formal|list|story|rewrite")
    private String revision;
}
