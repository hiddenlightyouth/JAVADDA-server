package dev.hidly.javadda.resume.data.dto;

import dev.hidly.javadda.resume.data.model.ResumeSkillDto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
public class ResumeSkillsRequestDto {
    @NotNull
    @Size(max = 100)
    private List<@Valid ResumeSkillDto> skills;
}
