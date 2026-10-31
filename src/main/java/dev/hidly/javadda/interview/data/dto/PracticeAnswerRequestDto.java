package dev.hidly.javadda.interview.data.dto;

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
public class PracticeAnswerRequestDto {
    /** 짧은 답도 채점해서 무엇이 빠졌는지 알려줘요. 비어 있으면 받지 않아요. */
    @NotBlank
    @Size(max = 5000)
    private String answer;
}
