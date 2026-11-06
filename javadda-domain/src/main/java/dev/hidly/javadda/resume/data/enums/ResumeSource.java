package dev.hidly.javadda.resume.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ResumeSource implements ApiEnum {
    PDF("pdf"),
    GITHUB("github"),
    NOTION("notion");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ResumeSource from(String value) {
        return ApiEnum.from(ResumeSource.class, value);
    }
}
