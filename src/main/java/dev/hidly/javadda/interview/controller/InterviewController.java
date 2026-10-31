package dev.hidly.javadda.interview.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.interview.data.dto.InterviewQuestionResponseDto;
import dev.hidly.javadda.interview.data.dto.PracticeAnswerRequestDto;
import dev.hidly.javadda.interview.data.dto.PracticeAnswerResponseDto;
import dev.hidly.javadda.interview.data.dto.PracticeFeedbackResponseDto;
import dev.hidly.javadda.interview.service.InterviewService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static dev.hidly.javadda.ai.service.AiService.AI_MODEL_HEADER;
import static dev.hidly.javadda.progress.service.ProgressService.PROGRESS_HEADER;

@RestController
@RequestMapping("/api/v1/reports/{reportId}/questions")
@RequiredArgsConstructor
public class InterviewController {
    private final InterviewService interviewService;

    @GetMapping
    @Operation(summary = "예상 면접 질문 조회 (나올 확률 순서)")
    public GlobalResponse<List<InterviewQuestionResponseDto>> getQuestions(@PathVariable Long reportId,
                                                                           @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                                           @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return interviewService.getQuestions(SecurityUtil.getUsername(), reportId, aiModel, progressId);
    }

    @PostMapping("/regenerate")
    @Operation(summary = "예상 면접 질문 새로 뽑기 (예전 질문과 겹치지 않게)")
    public GlobalResponse<List<InterviewQuestionResponseDto>> regenerateQuestions(@PathVariable Long reportId,
                                                                                  @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                                                  @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return interviewService.regenerateQuestions(SecurityUtil.getUsername(), reportId, aiModel, progressId);
    }

    @GetMapping("/answers")
    @Operation(summary = "이 리포트에서 연습한 답변 목록 (최근 것부터)")
    public GlobalResponse<List<PracticeAnswerResponseDto>> getAnswers(@PathVariable Long reportId) {
        return interviewService.getAnswers(SecurityUtil.getUsername(), reportId);
    }

    @PostMapping("/{questionId}/answers")
    @Operation(summary = "면접 연습 답변 채점")
    public GlobalResponse<PracticeFeedbackResponseDto> submitAnswer(@PathVariable Long reportId,
                                                                    @PathVariable String questionId,
                                                                    @Valid @RequestBody PracticeAnswerRequestDto practiceAnswerRequestDto,
                                                                    @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                                    @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return interviewService.submitAnswer(SecurityUtil.getUsername(), reportId, questionId, practiceAnswerRequestDto, aiModel, progressId);
    }
}
