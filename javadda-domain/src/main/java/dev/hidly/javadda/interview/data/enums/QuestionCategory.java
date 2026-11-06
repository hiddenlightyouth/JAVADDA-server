package dev.hidly.javadda.interview.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum QuestionCategory implements ApiEnum {
    TECH("tech"),
    PROJECT("project"),
    CS("cs"),
    CULTURE("culture");

    @JsonValue
    private final String value;

    @JsonCreator
    public static QuestionCategory from(String value) {
        return ApiEnum.from(QuestionCategory.class, value);
    }
}
