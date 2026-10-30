package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.ai.data.enums.AiProvider;

/** AI 공급자 하나(OpenAI, Claude)의 호출이에요. */
public interface AiClient {
    AiProvider provider();

    boolean enabled();

    AiReply send(String model, AiPrompt prompt);
}
