package dev.hidly.javadda.resume.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class ExternalFetchFailedException extends GlobalException {
    public ExternalFetchFailedException() {
        super(ErrorCode.EXTERNAL_FETCH_FAILED);
    }
}
