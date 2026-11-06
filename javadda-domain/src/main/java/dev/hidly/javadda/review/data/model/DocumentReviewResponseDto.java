package dev.hidly.javadda.review.data.model;

import dev.hidly.javadda.review.data.enums.DocType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** 프론트엔드 `gap.ts`의 DocumentReview와 같은 모양이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentReviewResponseDto {
    private DocType docType;
    /** 공고와의 부합도(0에서 100) */
    private int fitScore;
    private String summary;
    private List<ReviewParagraphDto> paragraphs;
    /** 더 어필할 점 */
    private List<String> appealMore;
    private LocalDateTime reviewedAt;
}
