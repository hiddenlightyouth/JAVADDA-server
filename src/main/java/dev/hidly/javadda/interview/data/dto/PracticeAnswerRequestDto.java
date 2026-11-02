package dev.hidly.javadda.interview.data.dto;

import dev.hidly.javadda.interview.data.enums.InterviewerPersona;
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

    /** 고른 가상 면접관(balanced, friendly, strict)이에요. 없으면 balanced예요. 성격에 따라 채점 기준과 말투가 달라요. */
    private InterviewerPersona interviewer;
}
