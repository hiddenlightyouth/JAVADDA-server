package dev.hidly.javadda.posting.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CareerLevel implements ApiEnum {
    ENTRY("entry"),
    JUNIOR("junior"),
    ANY("any");

    @JsonValue
    private final String value;

    @JsonCreator
    public static CareerLevel from(String value) {
        return ApiEnum.from(CareerLevel.class, value);
    }
}
