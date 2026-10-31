package dev.hidly.javadda.review.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.review.data.dto.DocumentReviewResponseDto;
import dev.hidly.javadda.review.data.dto.ReviewParagraphRequestDto;
import dev.hidly.javadda.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static dev.hidly.javadda.ai.service.AiService.AI_MODEL_HEADER;
import static dev.hidly.javadda.progress.service.ProgressService.PROGRESS_HEADER;

@RestController
@RequestMapping("/api/v1/reports/{reportId}/reviews")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    @GetMapping("/{docType}")
    @Operation(summary = "서류 검증 (docType은 coverLetter, resume, portfolio)")
    public GlobalResponse<DocumentReviewResponseDto> getReview(@PathVariable Long reportId, @PathVariable String docType,
                                                               @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                               @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return reviewService.getReview(SecurityUtil.getUsername(), reportId, docType, aiModel, progressId);
    }

    @PostMapping("/{docType}/regenerate")
    @Operation(summary = "서류 검증 다시 하기 (저장된 결과를 지우고 새로 만들어요)")
    public GlobalResponse<DocumentReviewResponseDto> regenerateReview(@PathVariable Long reportId, @PathVariable String docType,
                                                                      @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                                      @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return reviewService.regenerateReview(SecurityUtil.getUsername(), reportId, docType, aiModel, progressId);
    }

    @PostMapping("/{docType}/paragraphs/{paragraphId}/check")
    @Operation(summary = "고쳐 쓴 문단 하나만 다시 검증 (저장된 검증의 그 문단을 바꾸고 검증 전체를 돌려줘요)")
    public GlobalResponse<DocumentReviewResponseDto> recheckParagraph(@PathVariable Long reportId, @PathVariable String docType,
                                                                      @PathVariable String paragraphId,
                                                                      @Valid @RequestBody ReviewParagraphRequestDto request,
                                                                      @RequestHeader(value = AI_MODEL_HEADER, required = false) String aiModel,
                                                                      @RequestHeader(value = PROGRESS_HEADER, required = false) String progressId) {
        return reviewService.recheckParagraph(SecurityUtil.getUsername(), reportId, docType, paragraphId, request.getText(), aiModel, progressId);
    }
}
