package dev.hidly.javadda.common.response;

public class InvalidParameterException extends GlobalException {
    public InvalidParameterException() {
        super(ErrorCode.INVALID_PARAMETER);
    }
}
