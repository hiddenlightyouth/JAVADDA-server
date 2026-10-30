package dev.hidly.javadda.ai.service;

/** AI의 답(JSON 글자)과 쓴 토큰 수예요. */
public record AiReply(String json, int inputTokens, int outputTokens) {
}
