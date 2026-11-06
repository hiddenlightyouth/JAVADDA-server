package dev.hidly.javadda.common.jpa;

import jakarta.persistence.AttributeConverter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 목록이나 값 객체를 JSON 글자로 바꿔 한 컬럼에 저장해요.
 * 리포트의 갭 목록처럼 통째로 읽고 쓰는 값에 써요. 따로 조회할 값은 테이블로 나눠요.
 */
public abstract class JsonConverter<T> implements AttributeConverter<T, String> {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final TypeReference<T> type;

    protected JsonConverter(TypeReference<T> type) {
        this.type = type;
    }

    @Override
    public String convertToDatabaseColumn(T attribute) {
        return attribute == null ? null : MAPPER.writeValueAsString(attribute);
    }

    @Override
    public T convertToEntityAttribute(String dbData) {
        return dbData == null || dbData.isBlank() ? null : MAPPER.readValue(dbData, type);
    }
}
