package dev.hidly.javadda.blog.data.converter;

import dev.hidly.javadda.blog.data.model.BlogConcernDto;
import dev.hidly.javadda.common.jpa.JsonConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;

import java.util.List;

@Converter
public class BlogConcernListConverter extends JsonConverter<List<BlogConcernDto>> {
    public BlogConcernListConverter() {
        super(new TypeReference<>() {});
    }
}
