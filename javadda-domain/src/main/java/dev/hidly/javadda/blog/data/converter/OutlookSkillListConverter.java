package dev.hidly.javadda.blog.data.converter;

import dev.hidly.javadda.blog.data.model.OutlookSkillDto;
import dev.hidly.javadda.common.jpa.JsonConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class OutlookSkillListConverter extends JsonConverter<List<OutlookSkillDto>> {
    public OutlookSkillListConverter() {
        super(new TypeReference<>() {});
    }
}
