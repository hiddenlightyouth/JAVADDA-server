package dev.hidly.javadda.github.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class GithubConnectFailedException extends GlobalException {
    public GithubConnectFailedException() {
        super(ErrorCode.GITHUB_CONNECT_FAILED);
    }
}
