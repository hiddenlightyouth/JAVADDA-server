package dev.hidly.javadda.review.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.review.data.dto.DocumentReviewResponseDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

@Converter
public class DocumentReviewConverter extends JsonConverter<DocumentReviewResponseDto> {
    public DocumentReviewConverter() {
        super(new TypeReference<>() {});
    }
}
