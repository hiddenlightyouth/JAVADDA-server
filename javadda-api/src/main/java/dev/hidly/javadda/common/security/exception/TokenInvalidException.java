package dev.hidly.javadda.common.security.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class TokenInvalidException extends GlobalException {
    public TokenInvalidException() {
        super(ErrorCode.TOKEN_INVALID);
    }
}
