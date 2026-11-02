package dev.hidly.javadda.resume.data.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 사용자가 고친 프로젝트 경험이에요. 레포, 주소, 공개 여부, 팀이나 개인, 기간은 서버의 값을 그대로 둬요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProjectsRequestDto {
    @NotNull
    @Size(max = 3)
    private List<@Valid Project> projects;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Project {
        @NotNull
        @Size(max = 140)
        private String repo;
        @Size(max = 200)
        private String name;
        @Size(max = 300)
        private String headline;
        @Size(max = 1000)
        private String summary;
        @Size(max = 1000)
        private String role;
        @Size(max = 20)
        private List<@Size(max = 100) String> stack;
        @Size(max = 8)
        private List<@Valid Problem> problems;
        /** 없으면 포트폴리오는 그대로 둬요. */
        @Size(max = 8)
        private List<@Valid PortfolioSection> portfolio;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PortfolioSection {
        @NotNull
        @Size(max = 20)
        private String key;
        @Size(max = 8000)
        private String content;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Problem {
        @Size(max = 200)
        private String title;
        @Size(max = 2000)
        private String problem;
        @Size(max = 2000)
        private String cause;
        @Size(max = 2000)
        private String solution;
        @Size(max = 2000)
        private String effect;
        @Size(max = 2000)
        private String decision;
    }
}
