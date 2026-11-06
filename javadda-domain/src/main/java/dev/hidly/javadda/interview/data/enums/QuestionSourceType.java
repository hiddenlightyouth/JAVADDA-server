package dev.hidly.javadda.interview.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum QuestionSourceType implements ApiEnum {
    PARAGRAPH("paragraph"),
    GAP("gap"),
    STRENGTH("strength"),
    BLOG("blog"),
    CORPUS("corpus");

    @JsonValue
    private final String value;

    @JsonCreator
    public static QuestionSourceType from(String value) {
        return ApiEnum.from(QuestionSourceType.class, value);
    }
}
