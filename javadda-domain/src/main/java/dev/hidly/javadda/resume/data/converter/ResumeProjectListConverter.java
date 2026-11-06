package dev.hidly.javadda.resume.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.resume.data.model.ResumeProjectDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class ResumeProjectListConverter extends JsonConverter<List<ResumeProjectDto>> {
    public ResumeProjectListConverter() {
        super(new TypeReference<>() {});
    }
}
