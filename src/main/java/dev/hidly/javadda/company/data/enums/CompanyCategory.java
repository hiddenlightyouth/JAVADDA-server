package dev.hidly.javadda.company.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 기업이 어떤 사업을 하는지예요. 공고 탐색과 마감 달력에서 기업 대신 이 분류로 골라요. */
@Getter
@RequiredArgsConstructor
public enum CompanyCategory implements ApiEnum {
    SERVICE("service"),
    SAAS("saas"),
    COMMERCE("commerce"),
    FINANCE("finance"),
    AI("ai"),
    IT_SERVICE("it-service"),
    MANUFACTURING("manufacturing"),
    PUBLIC("public"),
    OTHER("other");

    @JsonValue
    private final String value;

    @JsonCreator
    public static CompanyCategory from(String value) {
        return ApiEnum.from(CompanyCategory.class, value);
    }
}
