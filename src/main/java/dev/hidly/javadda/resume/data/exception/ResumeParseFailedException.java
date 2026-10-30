package dev.hidly.javadda.resume.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class ResumeParseFailedException extends GlobalException {
    public ResumeParseFailedException() {
        super(ErrorCode.RESUME_PARSE_FAILED);
    }
}
