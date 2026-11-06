package dev.hidly.javadda.resume.data.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * GitHub 레포 하나로 쓴 이력서의 프로젝트 경험이에요. 포트폴리오 칸으로 보여주고, 서류 검증과 예상 질문은 문단으로 바꿔 써요.
 * kind(팀이나 개인)와 period(만든 달부터 마지막 푸시)는 AI가 아니라 서버가 정해요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProjectDto {
    /** 소유자/레포 */
    private String repo;
    private String url;
    private boolean privateRepo;
    private String name;
    private String headline;
    /** team 또는 personal */
    private String kind;
    private String period;
    private String summary;
    private String role;
    @Builder.Default
    private List<String> stack = new ArrayList<>();
    @Builder.Default
    private List<ResumeProblemDto> problems = new ArrayList<>();
    /** 포트폴리오 항목. 만들기 전이면 비어 있어요(예전에 저장한 것은 null일 수 있어요). */
    @Builder.Default
    private List<ResumePortfolioSectionDto> portfolio = new ArrayList<>();
}
