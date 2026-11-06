package dev.hidly.javadda.common.jpa;

import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class StringListConverter extends JsonConverter<List<String>> {
    public StringListConverter() {
        super(new TypeReference<>() {});
    }
}
