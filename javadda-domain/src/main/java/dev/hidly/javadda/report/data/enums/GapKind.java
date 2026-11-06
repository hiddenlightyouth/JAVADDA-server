package dev.hidly.javadda.report.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum GapKind implements ApiEnum {
    MISSING("missing"),
    PARTIAL("partial"),
    STRENGTH("strength");

    @JsonValue
    private final String value;

    @JsonCreator
    public static GapKind from(String value) {
        return ApiEnum.from(GapKind.class, value);
    }
}
