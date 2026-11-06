package dev.hidly.javadda.interview.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.interview.data.model.PracticeFeedbackResponseDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

@Converter
public class PracticeFeedbackConverter extends JsonConverter<PracticeFeedbackResponseDto> {
    public PracticeFeedbackConverter() {
        super(new TypeReference<>() {});
    }
}
