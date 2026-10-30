package dev.hidly.javadda.review.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.common.response.ApiEnum;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.service.ReportService;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.resume.data.exception.ResumeNotFoundException;
import dev.hidly.javadda.resume.service.ResumeService;
import dev.hidly.javadda.review.data.dto.DocumentReviewResponseDto;
import dev.hidly.javadda.review.data.entity.DocumentReview;
import dev.hidly.javadda.review.data.enums.DocType;
import dev.hidly.javadda.review.data.repository.DocumentReviewRepository;
import dev.hidly.javadda.skill.service.SkillService;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 서류 검증이에요. AI가 쓴 검증은 리포트와 문서 종류마다 저장해 두고 다시 써요. AI를 못 쓰면 규칙으로 쓰고 저장하지 않아요.
 * AI를 부르는 동안 DB 트랜잭션을 잡지 않아요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {
    private final AuthService authService;
    private final ReportService reportService;
    private final ResumeService resumeService;
    private final BlogService blogService;
    private final SkillService skillService;
    private final DocumentReviewer documentReviewer;
    private final ReviewAiWriter reviewAiWriter;
    private final DocumentReviewRepository documentReviewRepository;
    private final AiService aiService;

    public GlobalResponse<DocumentReviewResponseDto> getReview(String email, Long reportId, String docType, String aiModel) {
        DocType type = ApiEnum.from(DocType.class, docType);
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        User user = authService.getUserEntity(email);
        AnalysisReport report = reportService.getDoneReportEntity(user, reportId);

        Optional<DocumentReview> cached = documentReviewRepository.findByReportIdAndDocType(report.getId(), type);
        if (cached.isPresent()) {
            return GlobalResponse.ok(cached.get().getContent());
        }

        Resume resume = resumeService.findResumeOrPrimary(user, report.getResumeId())
                .orElseThrow(ResumeNotFoundException::new);
        String companyId = report.getPosting().getCompany().getId();
        List<String> blogTitles = blogService.findLatestPostTitles(companyId, 3);

        Optional<DocumentReviewResponseDto> written = reviewAiWriter.write(type, report, resume, blogTitles, model);
        if (written.isEmpty()) {
            return GlobalResponse.ok(documentReviewer.review(type, report, resume, skillService.getDictionary(),
                    blogTitles.stream().findFirst()));
        }
        try {
            documentReviewRepository.save(DocumentReview.builder()
                    .report(report)
                    .docType(type)
                    .content(written.get())
                    .aiModel(model.map(AiService.AiModel::id).orElse(null))
                    .createdAt(LocalDateTime.now())
                    .build());
        } catch (DataIntegrityViolationException e) {
            log.info("[getReview] 같은 서류 검증을 동시에 만들어 먼저 저장된 것을 둬요: {} {}", reportId, type);
        }
        return GlobalResponse.ok(written.get());
    }
}
