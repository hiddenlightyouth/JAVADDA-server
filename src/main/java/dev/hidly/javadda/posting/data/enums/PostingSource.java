package dev.hidly.javadda.posting.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PostingSource implements ApiEnum {
    WORKNET("worknet"),
    COMPANY("company"),
    PUBLIC("public");

    @JsonValue
    private final String value;

    @JsonCreator
    public static PostingSource from(String value) {
        return ApiEnum.from(PostingSource.class, value);
    }
}
