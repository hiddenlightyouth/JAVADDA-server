package dev.hidly.javadda.posting.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum JobFamily implements ApiEnum {
    BACKEND("backend"),
    FRONTEND("frontend"),
    MOBILE("mobile"),
    DATA("data"),
    DEVOPS("devops"),
    /** 개발이 아닌 직무(기획, 디자인, 영업, 사무 등)예요. */
    OTHER("other");

    @JsonValue
    private final String value;

    @JsonCreator
    public static JobFamily from(String value) {
        return ApiEnum.from(JobFamily.class, value);
    }
}
