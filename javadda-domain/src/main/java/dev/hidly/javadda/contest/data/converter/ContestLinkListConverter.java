package dev.hidly.javadda.contest.data.converter;

import dev.hidly.javadda.common.jpa.JsonConverter;
import dev.hidly.javadda.contest.data.model.ContestLinkDto;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class ContestLinkListConverter extends JsonConverter<List<ContestLinkDto>> {
    public ContestLinkListConverter() {
        super(new TypeReference<>() {});
    }
}
