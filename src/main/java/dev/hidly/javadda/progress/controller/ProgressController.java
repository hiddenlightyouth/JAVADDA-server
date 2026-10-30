package dev.hidly.javadda.progress.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.progress.data.dto.ProgressResponseDto;
import dev.hidly.javadda.progress.service.ProgressService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/progress")
@RequiredArgsConstructor
public class ProgressController {
    private final ProgressService progressService;

    @GetMapping("/{id}")
    @Operation(summary = "AI 작업 진행률 조회 (요청에 붙인 X-Progress-Id로 물어요)",
            description = "아직 시작하지 않았으면 0%, waiting이에요. 15분 동안 남아요.")
    public GlobalResponse<ProgressResponseDto> getProgress(@PathVariable String id) {
        return progressService.getProgress(SecurityUtil.getUsername(), id);
    }
}
