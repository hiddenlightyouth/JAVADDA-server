package dev.hidly.javadda.report.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.report.data.dto.ReportRequestDto;
import dev.hidly.javadda.report.data.dto.ReportResponseDto;
import dev.hidly.javadda.report.data.dto.ReportSummaryResponseDto;
import dev.hidly.javadda.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static dev.hidly.javadda.ai.service.AiService.AI_MODEL_HEADER;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reportService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "진단 시작 (202, pending 리포트를 돌려주고 GET으로 done이 될 때까지 다시 읽어요)",
            description = "같은 공고를 같은 서류로 이미 진단했으면 그 리포트를 돌려줘요. resumeId가 없으면 대표 이력서로 해요.")
    public GlobalResponse<ReportResponseDto> createReport(@Valid @RequestBody ReportRequestDto reportRequestDto,
                                                          @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel) {
        return reportService.createReport(SecurityUtil.getUsername(), reportRequestDto, aiModel);
    }

    @GetMapping
    @Operation(summary = "내 리포트 목록 조회")
    public GlobalResponse<List<ReportSummaryResponseDto>> getReports() {
        return reportService.getReports(SecurityUtil.getUsername());
    }

    @GetMapping("/{id}")
    @Operation(summary = "리포트 조회")
    public GlobalResponse<ReportResponseDto> getReport(@PathVariable Long id) {
        return reportService.getReport(SecurityUtil.getUsername(), id);
    }

    @PostMapping("/{id}/rerun")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "대표 이력서로 다시 진단 (예전 리포트는 지우고 새 pending 리포트를 돌려줘요)")
    public GlobalResponse<ReportResponseDto> rerunReport(@PathVariable Long id,
                                                         @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel) {
        return reportService.rerunReport(SecurityUtil.getUsername(), id, aiModel);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "리포트 지우기")
    public GlobalResponse<Void> deleteReport(@PathVariable Long id) {
        return reportService.deleteReport(SecurityUtil.getUsername(), id);
    }
}
