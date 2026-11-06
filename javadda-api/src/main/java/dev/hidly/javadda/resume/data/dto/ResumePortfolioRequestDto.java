package dev.hidly.javadda.resume.data.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumePortfolioRequestDto {
    /** 쓸 항목. 비우면 여덟 항목을 모두 써요. */
    @Size(max = 8)
    private List<@Pattern(regexp = "intro|period|team|stack|role|features|trouble|result") String> sections;
}
