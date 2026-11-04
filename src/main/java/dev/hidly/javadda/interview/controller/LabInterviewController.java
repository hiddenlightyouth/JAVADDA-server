package dev.hidly.javadda.interview.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.interview.data.dto.LabAnswerRequestDto;
import dev.hidly.javadda.interview.data.dto.PracticeFeedbackResponseDto;
import dev.hidly.javadda.interview.service.InterviewService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static dev.hidly.javadda.ai.service.AiService.AI_MODEL_HEADER;
import static dev.hidly.javadda.progress.service.ProgressService.PROGRESS_HEADER;

@RestController
@RequestMapping("/api/v1/labs/interview")
@RequiredArgsConstructor
public class LabInterviewController {
    private final InterviewService interviewService;

    @PostMapping("/answers")
    @Operation(summary = "잡아따 Labs 기술 면접 답변 채점 (리포트 없이, 저장하지 않아요)")
    public GlobalResponse<PracticeFeedbackResponseDto> gradeAnswer(@Valid @RequestBody LabAnswerRequestDto labAnswerRequestDto,
                                                                  @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                                  @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return interviewService.gradeLabAnswer(SecurityUtil.getUsername(), labAnswerRequestDto, aiModel, progressId);
    }
}
