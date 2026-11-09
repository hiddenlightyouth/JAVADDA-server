package dev.hidly.javadda.seen.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.seen.data.dto.ReadRequestDto;
import dev.hidly.javadda.seen.service.SeenService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class SeenController {
    private final SeenService seenService;

    @GetMapping("/api/v1/reads")
    @Operation(summary = "읽은 것 목록 조회(최근 것부터)")
    public GlobalResponse<List<String>> getReads() {
        return seenService.getReads(SecurityUtil.getUsername());
    }

    @PostMapping("/api/v1/reads")
    @Operation(summary = "읽은 것으로 적기")
    public GlobalResponse<Void> markRead(@Valid @RequestBody ReadRequestDto readRequestDto) {
        return seenService.markRead(SecurityUtil.getUsername(), readRequestDto);
    }

    @GetMapping("/api/v1/visits")
    @Operation(summary = "화면마다 마지막으로 연 때 조회")
    public GlobalResponse<Map<String, LocalDateTime>> getVisits() {
        return seenService.getVisits(SecurityUtil.getUsername());
    }

    @PutMapping("/api/v1/visits/{section}")
    @Operation(summary = "화면을 연 때 적기")
    public GlobalResponse<Map<String, LocalDateTime>> visit(@PathVariable String section) {
        return seenService.visit(SecurityUtil.getUsername(), section);
    }
}
