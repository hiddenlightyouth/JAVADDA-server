package dev.hidly.javadda.config.controller;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.config.data.dto.ServerConfigResponseDto;
import dev.hidly.javadda.github.service.GithubClient;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/config")
@RequiredArgsConstructor
public class ServerConfigController {
    private final AiService aiService;
    private final GithubClient githubClient;

    /** 관리자 API를 지원해요. 피드백, 소셜 로그인, 회원 탈퇴, 사용량 API는 꺼 둬요. AI 모델은 키가 있는 공급자의 것만, GitHub 연결은 켜 뒀을 때만 알려줘요. */
    @GetMapping
    @Operation(summary = "서버가 지원하는 기능 조회")
    public GlobalResponse<ServerConfigResponseDto> getConfig() {
        return GlobalResponse.ok(ServerConfigResponseDto.builder()
                .admin(true)
                .ai(aiService.getConfig())
                .githubConnectClientId(githubClient.enabled() ? githubClient.clientId() : null)
                .build());
    }
}
