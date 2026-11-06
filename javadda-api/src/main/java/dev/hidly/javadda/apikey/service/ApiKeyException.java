package dev.hidly.javadda.apikey.service;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

/** API 키로 부를 때의 오류예요(키 없음, 승인 전, 권한 없음, 한도 넘음 등). */
public class ApiKeyException extends GlobalException {
    public ApiKeyException(ErrorCode errorCode) {
        super(errorCode);
    }
}
