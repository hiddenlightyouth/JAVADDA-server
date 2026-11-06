package dev.hidly.javadda.resume.data.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 서류에서 읽은 역량 하나예요. 이력서 안에 이 모양 그대로 저장해요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeSkillDto {
    @NotBlank
    @Size(max = 100)
    private String name;

    /** 1부터 5까지. 3 이상이면 충분히 보여주는 것으로 봐요. */
    @NotNull
    @Min(1)
    @Max(5)
    private Integer level;

    /** 이렇게 판단한 근거 문장 */
    @Size(max = 500)
    private String evidence;
}
