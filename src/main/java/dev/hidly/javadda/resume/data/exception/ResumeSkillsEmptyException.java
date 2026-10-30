package dev.hidly.javadda.resume.data.exception;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;

public class ResumeSkillsEmptyException extends GlobalException {
    public ResumeSkillsEmptyException() {
        super(ErrorCode.RESUME_SKILLS_EMPTY);
    }
}
