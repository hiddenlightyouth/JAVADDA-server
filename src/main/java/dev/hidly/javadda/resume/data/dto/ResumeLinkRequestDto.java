package dev.hidly.javadda.resume.data.dto;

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
public class ResumeLinkRequestDto {
    /** github.com, notion.so, notion.site 주소만 받아요. */
    @NotBlank
    @Size(max = 1000)
    private String link;
}
