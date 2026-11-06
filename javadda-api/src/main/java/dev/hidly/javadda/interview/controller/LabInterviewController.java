package dev.hidly.javadda.interview.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.interview.data.dto.LabAnswerRequestDto;
import dev.hidly.javadda.interview.data.dto.LabAnswerResponseDto;
import dev.hidly.javadda.interview.data.model.PracticeFeedbackResponseDto;
import dev.hidly.javadda.interview.service.InterviewService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static dev.hidly.javadda.ai.service.AiService.AI_MODEL_HEADER;
import static dev.hidly.javadda.progress.service.ProgressService.PROGRESS_HEADER;

@RestController
@RequestMapping("/api/v1/labs/interview")
@RequiredArgsConstructor
public class LabInterviewController {
    private final InterviewService interviewService;

    @GetMapping("/answers")
    @Operation(summary = "잡아따 Labs 기술 면접에서 답한 기록 (최근 것부터)")
    public GlobalResponse<List<LabAnswerResponseDto>> getAnswers() {
        return interviewService.getLabAnswers(SecurityUtil.getUsername());
    }

    @PostMapping("/answers")
    @Operation(summary = "잡아따 Labs 기술 면접 답변 채점 (리포트 없이 계정에 저장해요)")
    public GlobalResponse<PracticeFeedbackResponseDto> gradeAnswer(@Valid @RequestBody LabAnswerRequestDto labAnswerRequestDto,
                                                                  @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                                  @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return interviewService.gradeLabAnswer(SecurityUtil.getUsername(), labAnswerRequestDto, aiModel, progressId);
    }
}
