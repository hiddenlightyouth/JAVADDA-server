package dev.hidly.javadda.report.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.skill.data.dto.CourseResponseDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class CourseListConverter extends JsonConverter<List<CourseResponseDto>> {
    public CourseListConverter() {
        super(new TypeReference<>() {});
    }
}
