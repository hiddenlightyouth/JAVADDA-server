package dev.hidly.javadda.report.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Requirement implements ApiEnum {
    REQUIRED("required"),
    PREFERRED("preferred");

    @JsonValue
    private final String value;

    @JsonCreator
    public static Requirement from(String value) {
        return ApiEnum.from(Requirement.class, value);
    }
}
