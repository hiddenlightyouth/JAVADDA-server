package dev.hidly.javadda.ai.service;

/** AI 호출이 실패했어요. 밖으로 내보내지 않고 AiService가 받아서 규칙 계산으로 넘어가요. */
public class AiCallException extends RuntimeException {
    private final boolean retryable;

    public AiCallException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
