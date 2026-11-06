package dev.hidly.javadda.posting.data.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PostingSort implements ApiEnum {
    /** 대표 이력서와의 적합도순. 로그인하지 않았거나 이력서가 없으면 최신순이에요. */
    FIT("fit"),
    RECENT("recent"),
    DEADLINE("deadline");

    @JsonValue
    private final String value;
}
