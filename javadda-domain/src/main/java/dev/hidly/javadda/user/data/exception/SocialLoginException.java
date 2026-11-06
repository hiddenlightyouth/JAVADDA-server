package dev.hidly.javadda.user.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

/** 소셜 로그인과 계정 연결의 오류예요(꺼져 있음, 계정 확인 실패, 이메일 없음, 이미 가입한 이메일, 다른 계정에 연결됨, 마지막 로그인 방법). */
public class SocialLoginException extends GlobalException {
    public SocialLoginException(ErrorCode errorCode) {
        super(errorCode);
    }
}
