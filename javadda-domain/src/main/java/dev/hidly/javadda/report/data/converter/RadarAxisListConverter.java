package dev.hidly.javadda.report.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.report.data.model.RadarAxisDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class RadarAxisListConverter extends JsonConverter<List<RadarAxisDto>> {
    public RadarAxisListConverter() {
        super(new TypeReference<>() {});
    }
}
