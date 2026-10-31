package dev.hidly.javadda.review.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.response.ApiEnum;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.common.text.PiiMasker;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.review.data.dto.DocumentReviewResponseDto;
import dev.hidly.javadda.review.data.dto.ReviewParagraphDto;
import dev.hidly.javadda.review.data.enums.DocType;
import dev.hidly.javadda.review.data.enums.ParagraphTag;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** 서류를 AI가 공고 기준으로 문단마다 첨삭해요. 쓸 수 없으면 빈 값이고, 부른 쪽이 규칙(DocumentReviewer)으로 해요. */
@Component
@RequiredArgsConstructor
public class ReviewAiWriter {
    /** AI에 보낼 서류 문단 수예요. 문단을 제목과 기간 줄에서 잘게 나눠서, 뒤쪽 내용(교육, 활동)이 빠지지 않게 넉넉히 둬요. */
    private static final int MAX_PARAGRAPHS = 12;

    private final AiService aiService;

    record PostingInput(String company, String title, String summary, List<String> required, List<String> preferred) {
    }

    record GapInput(String skill, String kind, String requirement) {
    }

    record Input(String docType, PostingInput posting, List<GapInput> gaps, List<String> paragraphs, List<String> blogPosts) {
    }

    record AiParagraph(String text, List<String> tags, String feedback) {
    }

    record AiReview(String summary, List<AiParagraph> paragraphs, List<String> appealMore) {
    }

    public Optional<DocumentReviewResponseDto> write(DocType docType, AnalysisReport report, Resume resume, List<String> blogPosts,
                                                     Optional<AiService.AiModel> model, Progress progress) {
        JobPosting posting = report.getPosting();
        Input input = new Input(
                docType.getValue(),
                new PostingInput(posting.getCompany().getName(), posting.getTitle(), posting.getSummary(), posting.getRequired(), posting.getPreferred()),
                report.getGaps().stream().map(gap -> new GapInput(gap.getSkill(), gap.getKind().getValue(), gap.getRequirement().getValue())).toList(),
                resume.getParagraphs().stream().limit(MAX_PARAGRAPHS).map(PiiMasker::mask).toList(),
                blogPosts);

        // 문단을 옮기고 문단마다 피드백을 붙여서, 옮길 문단 길이로 답의 길이를 어림해요.
        int expectedChars = input.paragraphs().stream().mapToInt(paragraph -> Math.min(paragraph.length(), 600) + 160).sum() + 600;
        return aiService.generate(model, "review", input, AiReview.class, 6000, progress, expectedChars).flatMap(reply -> {
            List<ReviewParagraphDto> paragraphs = new ArrayList<>();
            for (AiParagraph paragraph : reply.paragraphs() == null ? List.<AiParagraph>of() : reply.paragraphs()) {
                if (paragraph == null || paragraph.text() == null || paragraph.text().isBlank()) {
                    continue;
                }
                List<ParagraphTag> tags = (paragraph.tags() == null ? List.<String>of() : paragraph.tags()).stream()
                        .map(ReviewAiWriter::tagOf)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList();
                paragraphs.add(ReviewParagraphDto.builder()
                        .id(docType.getValue() + "-" + paragraphs.size())
                        .text(paragraph.text().strip())
                        .tags(tags.isEmpty() ? List.of(ParagraphTag.FIX) : tags)
                        .feedback(paragraph.feedback() == null ? "" : paragraph.feedback().strip())
                        .build());
            }
            if (paragraphs.isEmpty()) {
                return Optional.empty();
            }
            long good = paragraphs.stream().filter(paragraph -> paragraph.getTags().contains(ParagraphTag.GOOD)).count();
            int fitScore = (int) Math.min(100, Math.round(report.getFitScore() * 0.6 + (double) good / paragraphs.size() * 40));
            return Optional.of(DocumentReviewResponseDto.builder()
                    .docType(docType)
                    .fitScore(fitScore)
                    .summary(reply.summary() == null ? "" : reply.summary().strip())
                    .paragraphs(paragraphs)
                    .appealMore(reply.appealMore() == null ? List.of() : reply.appealMore().stream().filter(Objects::nonNull).map(String::strip).toList())
                    .reviewedAt(LocalDateTime.now())
                    .build());
        });
    }

    /**
     * 사용자가 고쳐 쓴 문단 하나만 같은 관점으로 다시 읽어요. 태그와 코멘트를 돌려주고, AI가 답하지 못하면 비어 있어요.
     * AI가 빠진 내용을 더해 여러 문단을 돌려주면 고쳐 쓴 글과 가장 비슷한 문단(빠졌어요가 아닌 첫 문단)을 써요.
     */
    public Optional<ReviewParagraphDto> recheck(DocType docType, AnalysisReport report, String text, List<String> blogPosts,
                                                Optional<AiService.AiModel> model, Progress progress) {
        JobPosting posting = report.getPosting();
        Input input = new Input(
                docType.getValue(),
                new PostingInput(posting.getCompany().getName(), posting.getTitle(), posting.getSummary(), posting.getRequired(), posting.getPreferred()),
                report.getGaps().stream().map(gap -> new GapInput(gap.getSkill(), gap.getKind().getValue(), gap.getRequirement().getValue())).toList(),
                List.of(PiiMasker.mask(text)),
                blogPosts);
        return aiService.generate(model, "review", input, AiReview.class, 1500, progress, Math.min(text.length(), 600) + 900).flatMap(reply -> {
            List<AiParagraph> items = reply.paragraphs() == null ? List.of() : reply.paragraphs().stream().filter(Objects::nonNull).toList();
            Optional<AiParagraph> picked = items.stream()
                    .filter(item -> item.tags() == null || !item.tags().contains("missing"))
                    .findFirst()
                    .or(() -> items.stream().findFirst());
            return picked.map(item -> {
                List<ParagraphTag> tags = (item.tags() == null ? List.<String>of() : item.tags()).stream()
                        .map(ReviewAiWriter::tagOf)
                        .filter(Objects::nonNull)
                        .filter(tag -> tag != ParagraphTag.MISSING)
                        .distinct()
                        .toList();
                return ReviewParagraphDto.builder()
                        .text(text.strip())
                        .tags(tags.isEmpty() ? List.of(ParagraphTag.FIX) : tags)
                        .feedback(item.feedback() == null ? "" : item.feedback().strip())
                        .build();
            });
        });
    }

    private static ParagraphTag tagOf(String value) {
        try {
            return ApiEnum.from(ParagraphTag.class, value);
        } catch (InvalidParameterException e) {
            return null;
        }
    }
}
