package dev.hidly.javadda.review.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DocType implements ApiEnum {
    COVER_LETTER("coverLetter"),
    RESUME("resume"),
    PORTFOLIO("portfolio");

    @JsonValue
    private final String value;

    @JsonCreator
    public static DocType from(String value) {
        return ApiEnum.from(DocType.class, value);
    }
}
