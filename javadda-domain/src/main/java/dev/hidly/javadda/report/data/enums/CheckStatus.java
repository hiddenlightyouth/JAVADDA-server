package dev.hidly.javadda.report.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CheckStatus implements ApiEnum {
    MET("met"),
    PARTIAL("partial"),
    MISSING("missing");

    @JsonValue
    private final String value;

    @JsonCreator
    public static CheckStatus from(String value) {
        return ApiEnum.from(CheckStatus.class, value);
    }
}
