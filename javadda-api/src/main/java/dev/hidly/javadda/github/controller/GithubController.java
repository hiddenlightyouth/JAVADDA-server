package dev.hidly.javadda.github.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.github.data.dto.GithubConnectRequestDto;
import dev.hidly.javadda.github.data.dto.GithubConnectionResponseDto;
import dev.hidly.javadda.github.data.dto.GithubRepoResponseDto;
import dev.hidly.javadda.github.service.GithubService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/github")
@RequiredArgsConstructor
public class GithubController {
    private final GithubService githubService;

    @GetMapping("/connection")
    @Operation(summary = "연결한 GitHub 계정 조회 (연결하지 않았으면 connected가 false예요)")
    public GlobalResponse<GithubConnectionResponseDto> getConnection() {
        return githubService.getConnection(SecurityUtil.getUsername());
    }

    @PostMapping("/connection")
    @Operation(summary = "GitHub 인가 코드로 계정 연결 (repo 권한이면 비공개 레포도 읽어요)")
    public GlobalResponse<GithubConnectionResponseDto> connect(@Valid @RequestBody GithubConnectRequestDto githubConnectRequestDto) {
        return githubService.connect(SecurityUtil.getUsername(), githubConnectRequestDto);
    }

    @DeleteMapping("/connection")
    @Operation(summary = "GitHub 연결 끊기 (GitHub에 준 권한도 거둬요)")
    public GlobalResponse<Void> disconnect() {
        return githubService.disconnect(SecurityUtil.getUsername());
    }

    @GetMapping("/repos")
    @Operation(summary = "연결한 계정으로 볼 수 있는 레포 목록 (비공개 포함, 최근에 푸시한 것부터 300개까지)")
    public GlobalResponse<List<GithubRepoResponseDto>> listRepos() {
        return githubService.listRepos(SecurityUtil.getUsername());
    }
}
