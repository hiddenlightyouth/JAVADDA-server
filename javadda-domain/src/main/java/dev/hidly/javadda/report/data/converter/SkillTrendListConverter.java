package dev.hidly.javadda.report.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.report.data.model.SkillTrendDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class SkillTrendListConverter extends JsonConverter<List<SkillTrendDto>> {
    public SkillTrendListConverter() {
        super(new TypeReference<>() {});
    }
}
