package dev.hidly.javadda.report.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.report.data.model.SkillGapDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class SkillGapListConverter extends JsonConverter<List<SkillGapDto>> {
    public SkillGapListConverter() {
        super(new TypeReference<>() {});
    }
}
