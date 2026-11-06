package dev.hidly.javadda.resume.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class ResumeLinkInvalidException extends GlobalException {
    public ResumeLinkInvalidException() {
        super(ErrorCode.RESUME_LINK_INVALID);
    }
}
