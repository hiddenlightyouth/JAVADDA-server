package dev.hidly.javadda.posting.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class PostingNotFoundException extends GlobalException {
    public PostingNotFoundException() {
        super(ErrorCode.POSTING_NOT_FOUND);
    }
}
