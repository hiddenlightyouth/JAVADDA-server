package dev.hidly.javadda.interview.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.interview.data.model.InterviewQuestionResponseDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class InterviewQuestionListConverter extends JsonConverter<List<InterviewQuestionResponseDto>> {
    public InterviewQuestionListConverter() {
        super(new TypeReference<>() {});
    }
}
