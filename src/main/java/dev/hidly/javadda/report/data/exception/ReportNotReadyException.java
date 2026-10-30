package dev.hidly.javadda.report.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class ReportNotReadyException extends GlobalException {
    public ReportNotReadyException() {
        super(ErrorCode.REPORT_NOT_READY);
    }
}
