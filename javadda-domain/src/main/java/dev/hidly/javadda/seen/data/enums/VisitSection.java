package dev.hidly.javadda.seen.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 사이드바에서 New를 다는 화면이에요. */
@Getter
@RequiredArgsConstructor
public enum VisitSection implements ApiEnum {
    EXPLORE("explore"),
    BLOGS("blogs"),
    CONTESTS("contests");

    @JsonValue
    private final String value;

    @JsonCreator
    public static VisitSection from(String value) {
        return ApiEnum.from(VisitSection.class, value);
    }
}
