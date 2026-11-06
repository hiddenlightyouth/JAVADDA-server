package dev.hidly.javadda.ai.data.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AiProvider implements ApiEnum {
    OPENAI("openai"),
    CLAUDE("claude");

    @JsonValue
    private final String value;
}
