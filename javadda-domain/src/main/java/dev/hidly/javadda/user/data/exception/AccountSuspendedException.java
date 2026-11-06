package dev.hidly.javadda.user.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class AccountSuspendedException extends GlobalException {
    public AccountSuspendedException() {
        super(ErrorCode.ACCOUNT_SUSPENDED);
    }
}
