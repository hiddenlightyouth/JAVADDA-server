package dev.hidly.javadda.review.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.common.response.ApiEnum;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.progress.service.ProgressService;
import dev.hidly.javadda.progress.service.SingleFlight;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.service.ReportService;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.resume.data.exception.ResumeNotFoundException;
import dev.hidly.javadda.resume.service.ResumeService;
import dev.hidly.javadda.review.data.dto.DocumentReviewResponseDto;
import dev.hidly.javadda.review.data.dto.ReviewParagraphDto;
import dev.hidly.javadda.review.data.enums.ParagraphTag;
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
    private final ProgressService progressService;
    /** 같은 리포트와 문서 종류의 검증을 동시에 두 번 만들지 않아요(미리 만들기와 사용자의 요청이 겹칠 때). */
    private final SingleFlight<DocumentReviewResponseDto> flights = new SingleFlight<>();

    public GlobalResponse<DocumentReviewResponseDto> getReview(String email, Long reportId, String docType, String aiModel,
                                                               String progressId) {
        return getReview(email, reportId, docType, aiModel, progressId, false);
    }

    /** 서류 검증을 다시 해요. 저장된 결과를 지우고 새로 만들어요. 재검증 버튼이 불러요. */
    public GlobalResponse<DocumentReviewResponseDto> regenerateReview(String email, Long reportId, String docType, String aiModel,
                                                                      String progressId) {
        return getReview(email, reportId, docType, aiModel, progressId, true);
    }

    /**
     * 사용자가 앱 안에서 고쳐 쓴 문단 하나만 다시 검증해요. 저장된 검증에서 그 문단의 글, 태그, 코멘트를 바꾸고 부합도를 다시 계산해서
     * 검증 전체를 돌려줘요. AI가 답하지 못하면 숫자로 된 성과가 있는지만 보고 규칙으로 태그를 붙여요.
     */
    public GlobalResponse<DocumentReviewResponseDto> recheckParagraph(String email, Long reportId, String docType, String paragraphId,
                                                                      String text, String aiModel, String progressId) {
        DocType type = ApiEnum.from(DocType.class, docType);
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        try {
            progress.stage("preparing", 0, 10);
            User user = authService.getUserEntity(email);
            AnalysisReport report = reportService.getDoneReportEntity(user, reportId);
            // AI가 실패해 규칙으로 만든 검증은 저장되지 않아요. 저장본이 없으면 지금 검증을 만들어 저장한 뒤 그 문단을 고쳐요.
            DocumentReview saved = documentReviewRepository.findByReportIdAndDocType(report.getId(), type).orElseGet(() -> {
                DocumentReviewResponseDto content = review(email, reportId, type, model, Progress.none(), false);
                return documentReviewRepository.findByReportIdAndDocType(report.getId(), type).orElseGet(() -> documentReviewRepository.save(
                        DocumentReview.builder().report(report).docType(type).content(content).createdAt(LocalDateTime.now()).build()));
            });
            List<String> blogTitles = blogService.findLatestPostTitles(report.getPosting().getCompany().getId(), 3);
            progress.stage("reviewing", 10, 95);
            ReviewParagraphDto checked = reviewAiWriter.recheck(type, report, text, blogTitles, model, progress)
                    .orElseGet(() -> ReviewParagraphDto.builder()
                            .text(text.strip())
                            .tags(text.matches("(?s).*\\d.*") ? List.of(ParagraphTag.GOOD) : List.of(ParagraphTag.FIX))
                            .feedback(text.matches("(?s).*\\d.*")
                                    ? "성과가 숫자로 드러나서 좋아요. 공고의 필수 역량과 어떻게 이어지는지 한 문장 더하면 더 좋아요."
                                    : "결과를 숫자로 보여주면 좋아요. 무엇을 바꿨고 얼마나 나아졌는지 전과 후를 나란히 적어 보세요.")
                            .build());
            checked.setId(paragraphId);

            DocumentReviewResponseDto content = saved.getContent();
            List<ReviewParagraphDto> paragraphs = content.getParagraphs().stream()
                    .map(paragraph -> paragraph.getId().equals(paragraphId) ? checked : paragraph)
                    .toList();
            long good = paragraphs.stream().filter(paragraph -> paragraph.getTags().contains(ParagraphTag.GOOD)).count();
            int fitScore = (int) Math.min(100, Math.round(report.getFitScore() * 0.6 + (double) good / Math.max(1, paragraphs.size()) * 40));
            // 새 객체로 바꿔 넣어야 저장할 때 바뀐 것으로 알아요.
            DocumentReviewResponseDto updated = DocumentReviewResponseDto.builder()
                    .docType(content.getDocType())
                    .fitScore(fitScore)
                    .summary(content.getSummary())
                    .paragraphs(paragraphs)
                    .appealMore(content.getAppealMore())
                    .reviewedAt(LocalDateTime.now())
                    .build();
            saved.setContent(updated);
            documentReviewRepository.save(saved);
            progress.complete();
            return GlobalResponse.ok(updated);
        } catch (RuntimeException e) {
            progress.fail();
            throw e;
        }
    }

    private GlobalResponse<DocumentReviewResponseDto> getReview(String email, Long reportId, String docType, String aiModel,
                                                                String progressId, boolean fresh) {
        DocType type = ApiEnum.from(DocType.class, docType);
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        try {
            DocumentReviewResponseDto review = review(email, reportId, type, model, progress, fresh);
            progress.complete();
            return GlobalResponse.ok(review);
        } catch (RuntimeException e) {
            progress.fail();
            throw e;
        }
    }

    private DocumentReviewResponseDto review(String email, Long reportId, DocType type, Optional<AiService.AiModel> model,
                                             Progress progress, boolean fresh) {
        progress.stage("preparing", 0, 8);
        User user = authService.getUserEntity(email);
        AnalysisReport report = reportService.getDoneReportEntity(user, reportId);

        Optional<DocumentReview> cached = documentReviewRepository.findByReportIdAndDocType(report.getId(), type);
        if (cached.isPresent() && fresh) {
            // 다시 검증하면 저장된 결과를 지우고 새로 만들어요.
            documentReviewRepository.delete(cached.get());
            documentReviewRepository.flush();
        } else if (cached.isPresent()) {
            return cached.get().getContent();
        }

        Resume resume = resumeService.findResumeOrPrimary(user, report.getResumeId())
                .orElseThrow(ResumeNotFoundException::new);
        progress.stage("reviewing", 8, 97);
        return flights.run(report.getId() + ":" + type.name(), progress, running -> write(report, resume, type, model, running));
    }

    /**
     * 리포트를 다 만들면 뒤에서 불러요. 아직 없는 검증을 미리 만들어 저장해요. 이미 있거나 만들고 있으면 넘어가요.
     * 실패해도 사용자가 탭을 열 때 다시 만들어요.
     */
    public void prefetch(String email, Long reportId, DocType type, Optional<AiService.AiModel> model) {
        try {
            if (flights.isRunning(reportId + ":" + type.name()) || documentReviewRepository.findByReportIdAndDocType(reportId, type).isPresent()) {
                return;
            }
            review(email, reportId, type, model, Progress.none(), false);
        } catch (RuntimeException e) {
            log.warn("[prefetch] 서류 검증을 미리 만들지 못함: {} {} {}", reportId, type, e.getMessage());
        }
    }

    private DocumentReviewResponseDto write(AnalysisReport report, Resume resume, DocType type, Optional<AiService.AiModel> model,
                                            Progress progress) {
        // 기다리는 사이에 다른 쪽(미리 만들기)이 저장했으면 그것을 써요.
        Optional<DocumentReview> saved = documentReviewRepository.findByReportIdAndDocType(report.getId(), type);
        if (saved.isPresent()) {
            return saved.get().getContent();
        }
        Long reportId = report.getId();
        String companyId = report.getPosting().getCompany().getId();
        List<String> blogTitles = blogService.findLatestPostTitles(companyId, 3);

        Optional<DocumentReviewResponseDto> written = reviewAiWriter.write(type, report, resume, blogTitles, model, progress);
        if (written.isEmpty()) {
            return documentReviewer.review(type, report, resume, skillService.getDictionary(), blogTitles.stream().findFirst());
        }
        progress.stage("saving", 97, 99);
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
        return written.get();
    }
}
