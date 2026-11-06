package dev.hidly.javadda.resume.data.converter;

import dev.hidly.javadda.resume.data.model.ResumeSkillDto;

import dev.hidly.javadda.common.jpa.JsonConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class ResumeSkillListConverter extends JsonConverter<List<ResumeSkillDto>> {
    public ResumeSkillListConverter() {
        super(new TypeReference<>() {});
    }
}
