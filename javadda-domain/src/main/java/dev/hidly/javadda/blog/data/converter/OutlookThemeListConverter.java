package dev.hidly.javadda.blog.data.converter;

import dev.hidly.javadda.blog.data.model.OutlookThemeDto;
import dev.hidly.javadda.common.jpa.JsonConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class OutlookThemeListConverter extends JsonConverter<List<OutlookThemeDto>> {
    public OutlookThemeListConverter() {
        super(new TypeReference<>() {});
    }
}
