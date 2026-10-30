package dev.hidly.javadda.ai.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class AiModelInvalidException extends GlobalException {
    public AiModelInvalidException() {
        super(ErrorCode.AI_MODEL_INVALID);
    }
}
