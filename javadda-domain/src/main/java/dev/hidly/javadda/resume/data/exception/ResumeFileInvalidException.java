package dev.hidly.javadda.resume.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class ResumeFileInvalidException extends GlobalException {
    public ResumeFileInvalidException() {
        super(ErrorCode.RESUME_FILE_INVALID);
    }
}
