package dev.hidly.javadda.report.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.report.data.model.ScoreItemDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class ScoreItemListConverter extends JsonConverter<List<ScoreItemDto>> {
    public ScoreItemListConverter() {
        super(new TypeReference<>() {});
    }
}
