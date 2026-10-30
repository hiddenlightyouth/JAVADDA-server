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
    /** 화면과 같이 10자가 넘어야 채점해요. */
    @NotBlank
    @Size(min = 11, max = 5000)
    private String answer;
}
