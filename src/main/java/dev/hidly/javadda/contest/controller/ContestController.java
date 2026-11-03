package dev.hidly.javadda.contest.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.contest.data.dto.ContestResponseDto;
import dev.hidly.javadda.contest.service.ContestService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/contests")
@RequiredArgsConstructor
public class ContestController {
    private final ContestService contestService;

    @GetMapping
    @Operation(summary = "마감하지 않은 공모전 목록 조회 (링커리어, 캠퍼스픽, 위비티, 씽굿에서 모은 것)")
    public GlobalResponse<List<ContestResponseDto>> getContests() {
        return contestService.getContests();
    }
}
