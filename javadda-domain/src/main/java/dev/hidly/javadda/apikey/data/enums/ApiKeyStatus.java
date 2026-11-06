package dev.hidly.javadda.apikey.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** API 키의 상태예요. 승인된 키만 부를 수 있어요. */
@Getter
@RequiredArgsConstructor
public enum ApiKeyStatus implements ApiEnum {
    /** 요청했고 관리자가 아직 보지 않았어요. */
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected"),
    /** 쓰다가 사용자나 관리자가 멈췄어요. 다시 켤 수 없어요. */
    REVOKED("revoked");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ApiKeyStatus from(String value) {
        return ApiEnum.from(ApiKeyStatus.class, value);
    }
}
