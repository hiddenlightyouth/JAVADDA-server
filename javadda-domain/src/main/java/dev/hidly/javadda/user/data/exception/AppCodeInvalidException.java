package dev.hidly.javadda.user.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class AppCodeInvalidException extends GlobalException {
    public AppCodeInvalidException() {
        super(ErrorCode.VERIFICATION_INVALID);
    }
}
