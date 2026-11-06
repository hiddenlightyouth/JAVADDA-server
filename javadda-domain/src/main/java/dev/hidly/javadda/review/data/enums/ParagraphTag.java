package dev.hidly.javadda.review.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ParagraphTag implements ApiEnum {
    GOOD("good"),
    FIX("fix"),
    MISSING("missing"),
    INTERVIEW("interview");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ParagraphTag from(String value) {
        return ApiEnum.from(ParagraphTag.class, value);
    }
}
