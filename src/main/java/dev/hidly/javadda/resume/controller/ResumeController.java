package dev.hidly.javadda.resume.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.resume.data.dto.ResumeGithubRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeLinkRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumePortfolioRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumePortfolioReviseRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeProjectReviseRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeProjectsRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeResponseDto;
import dev.hidly.javadda.resume.data.dto.ResumeShelfResponseDto;
import dev.hidly.javadda.resume.data.dto.ResumeSkillsRequestDto;
import dev.hidly.javadda.resume.service.ResumeService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import static dev.hidly.javadda.ai.service.AiService.AI_MODEL_HEADER;
import static dev.hidly.javadda.progress.service.ProgressService.PROGRESS_HEADER;

@RestController
@RequestMapping("/api/v1/resumes")
@RequiredArgsConstructor
public class ResumeController {
    private final ResumeService resumeService;

    @GetMapping
    @Operation(summary = "내 서류 목록과 대표 서류 조회")
    public GlobalResponse<ResumeShelfResponseDto> getShelf() {
        return resumeService.getShelf(SecurityUtil.getUsername());
    }

    @GetMapping("/{id}")
    @Operation(summary = "서류 조회")
    public GlobalResponse<ResumeResponseDto> getResume(@PathVariable Long id) {
        return resumeService.getResume(SecurityUtil.getUsername(), id);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "PDF 서류 올리기 (AI가 역량과 문단을 읽어 저장해요. X-AI-Model로 모델을 골라요)")
    public GlobalResponse<ResumeResponseDto> uploadFile(@RequestPart("file") MultipartFile file,
                                                        @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                        @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return resumeService.uploadFile(SecurityUtil.getUsername(), file, aiModel, progressId);
    }

    @PostMapping("/link")
    @Operation(summary = "GitHub나 노션 링크로 서류 올리기")
    public GlobalResponse<ResumeResponseDto> uploadLink(@Valid @RequestBody ResumeLinkRequestDto resumeLinkRequestDto,
                                                        @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                        @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return resumeService.uploadLink(SecurityUtil.getUsername(), resumeLinkRequestDto, aiModel, progressId);
    }

    @PostMapping("/github")
    @Operation(summary = "연결한 GitHub 계정의 레포(비공개 포함, 3개까지)로 이력서와 포트폴리오를 함께 만들기")
    public GlobalResponse<ResumeResponseDto> createFromGithub(@Valid @RequestBody ResumeGithubRequestDto resumeGithubRequestDto,
                                                              @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                              @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return resumeService.createFromGithub(SecurityUtil.getUsername(), resumeGithubRequestDto, aiModel, progressId);
    }

    @PostMapping("/{id}/projects")
    @Operation(summary = "GitHub로 만든 서류에 레포(3개까지, 서류 하나에 6개까지)를 더해 프로젝트 경험과 포트폴리오 쓰기")
    public GlobalResponse<ResumeResponseDto> addGithubProjects(@PathVariable Long id,
                                                               @Valid @RequestBody ResumeGithubRequestDto resumeGithubRequestDto,
                                                               @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                               @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return resumeService.addGithubProjects(SecurityUtil.getUsername(), id, resumeGithubRequestDto, aiModel, progressId);
    }

    @PostMapping("/{id}/projects/{project}/revise")
    @Operation(summary = "GitHub로 만든 서류의 문제 해결 경험 하나를 AI로 고치거나 새로 더하기 (shorter, concrete, numbers, rewrite, another, add)")
    public GlobalResponse<ResumeResponseDto> reviseProject(@PathVariable Long id, @PathVariable int project,
                                                           @Valid @RequestBody ResumeProjectReviseRequestDto resumeProjectReviseRequestDto,
                                                           @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                           @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return resumeService.reviseProject(SecurityUtil.getUsername(), id, project, resumeProjectReviseRequestDto, aiModel, progressId);
    }

    @PostMapping("/{id}/projects/{project}/portfolio")
    @Operation(summary = "GitHub 프로젝트의 포트폴리오 항목을 AI로 쓰기 (sections를 비우면 여덟 항목 모두)")
    public GlobalResponse<ResumeResponseDto> writePortfolio(@PathVariable Long id, @PathVariable int project,
                                                            @Valid @RequestBody(required = false) ResumePortfolioRequestDto resumePortfolioRequestDto,
                                                            @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                            @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return resumeService.writePortfolio(SecurityUtil.getUsername(), id, project, resumePortfolioRequestDto, aiModel, progressId);
    }

    @PostMapping("/{id}/projects/{project}/portfolio/{section}/revise")
    @Operation(summary = "포트폴리오 항목 하나를 AI로 고치기 (shorter, longer, numbers, formal, list, story, rewrite)")
    public GlobalResponse<ResumeResponseDto> revisePortfolio(@PathVariable Long id, @PathVariable int project, @PathVariable String section,
                                                             @Valid @RequestBody ResumePortfolioReviseRequestDto resumePortfolioReviseRequestDto,
                                                             @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                             @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return resumeService.revisePortfolio(SecurityUtil.getUsername(), id, project, section, resumePortfolioReviseRequestDto, aiModel, progressId);
    }

    @PutMapping("/{id}/projects")
    @Operation(summary = "GitHub로 만든 서류의 프로젝트 경험을 직접 고쳐 저장하기")
    public GlobalResponse<ResumeResponseDto> updateProjects(@PathVariable Long id,
                                                            @Valid @RequestBody ResumeProjectsRequestDto resumeProjectsRequestDto) {
        return resumeService.updateProjects(SecurityUtil.getUsername(), id, resumeProjectsRequestDto);
    }

    @PutMapping("/{id}/skills")
    @Operation(summary = "서류의 역량 고치기")
    public GlobalResponse<ResumeResponseDto> updateSkills(@PathVariable Long id,
                                                          @Valid @RequestBody ResumeSkillsRequestDto resumeSkillsRequestDto) {
        return resumeService.updateSkills(SecurityUtil.getUsername(), id, resumeSkillsRequestDto);
    }

    @PutMapping("/{id}/primary")
    @Operation(summary = "대표 이력서로 정하기")
    public GlobalResponse<ResumeResponseDto> setPrimary(@PathVariable Long id) {
        return resumeService.setPrimary(SecurityUtil.getUsername(), id);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "서류 지우기")
    public GlobalResponse<Void> deleteResume(@PathVariable Long id) {
        return resumeService.deleteResume(SecurityUtil.getUsername(), id);
    }
}
