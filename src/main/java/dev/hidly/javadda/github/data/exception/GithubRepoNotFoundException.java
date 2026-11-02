package dev.hidly.javadda.github.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class GithubRepoNotFoundException extends GlobalException {
    public GithubRepoNotFoundException() {
        super(ErrorCode.GITHUB_REPO_NOT_FOUND);
    }
}
