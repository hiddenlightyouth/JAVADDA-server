package dev.hidly.javadda.resume.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class AiWriteFailedException extends GlobalException {
    public AiWriteFailedException() {
        super(ErrorCode.AI_WRITE_FAILED);
    }
}
