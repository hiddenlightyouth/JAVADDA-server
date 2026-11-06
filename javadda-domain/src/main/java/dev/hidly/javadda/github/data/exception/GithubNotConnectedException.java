package dev.hidly.javadda.github.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class GithubNotConnectedException extends GlobalException {
    public GithubNotConnectedException() {
        super(ErrorCode.GITHUB_NOT_CONNECTED);
    }
}
