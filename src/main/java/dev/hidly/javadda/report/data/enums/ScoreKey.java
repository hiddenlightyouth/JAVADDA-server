package dev.hidly.javadda.report.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ScoreKey implements ApiEnum {
    REQUIRED("required"),
    PREFERRED("preferred"),
    EXPERIENCE("experience"),
    RECENCY("recency");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ScoreKey from(String value) {
        return ApiEnum.from(ScoreKey.class, value);
    }
}
