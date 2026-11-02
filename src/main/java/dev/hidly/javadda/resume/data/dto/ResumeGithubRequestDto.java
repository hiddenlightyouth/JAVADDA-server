package dev.hidly.javadda.resume.data.dto;

import jakarta.validation.constraints.NotEmpty;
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
public class ResumeGithubRequestDto {
    /** 소유자/레포. 연결한 GitHub 계정으로 볼 수 있는 레포만 받아요(비공개 포함). */
    @NotEmpty
    @Size(max = 3)
    private List<@Size(max = 140) String> repos;
}
