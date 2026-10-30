package dev.hidly.javadda.report.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportStatus implements ApiEnum {
    PENDING("pending"),
    DONE("done"),
    FAILED("failed");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ReportStatus from(String value) {
        return ApiEnum.from(ReportStatus.class, value);
    }
}
