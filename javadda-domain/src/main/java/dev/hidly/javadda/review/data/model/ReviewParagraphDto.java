package dev.hidly.javadda.review.data.model;

import dev.hidly.javadda.review.data.enums.ParagraphTag;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 서류 문단 하나와 태그, 피드백이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewParagraphDto {
    private String id;
    private String text;
    private List<ParagraphTag> tags;
    private String feedback;
}
