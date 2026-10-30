package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.ai.data.enums.AiProvider;

import java.util.function.IntConsumer;

/** AI 공급자 하나(OpenAI, Claude)의 호출이에요. 답은 스트림으로 받고, 지금까지 받은 글자 수를 onChars로 알려요. */
public interface AiClient {
    AiProvider provider();

    boolean enabled();

    AiReply send(String model, AiPrompt prompt, IntConsumer onChars);
}
