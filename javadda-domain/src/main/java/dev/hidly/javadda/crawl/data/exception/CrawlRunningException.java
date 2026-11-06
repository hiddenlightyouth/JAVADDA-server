package dev.hidly.javadda.crawl.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class CrawlRunningException extends GlobalException {
    public CrawlRunningException() {
        super(ErrorCode.CRAWL_RUNNING);
    }
}
