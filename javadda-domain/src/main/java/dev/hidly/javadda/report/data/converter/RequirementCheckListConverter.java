package dev.hidly.javadda.report.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.report.data.model.RequirementCheckDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class RequirementCheckListConverter extends JsonConverter<List<RequirementCheckDto>> {
    public RequirementCheckListConverter() {
        super(new TypeReference<>() {});
    }
}
