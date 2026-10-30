package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.ai.data.enums.AiProvider;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Claude Messages API(POST /v1/messages, stream)로 불러요. 답은 Structured Outputs(output_config.format json_schema)로 받아요.
 * content_block_delta의 text_delta를 이어 붙이고, message_start와 message_delta에서 토큰 수와 멈춘 이유를 읽어요.
 */
@Component
public class ClaudeClient implements AiClient {
    private static final String API_VERSION = "2023-06-01";

    private final AiProperties properties;
    private final ObjectMapper objectMapper;

    public ClaudeClient(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public AiProvider provider() {
        return AiProvider.CLAUDE;
    }

    @Override
    public boolean enabled() {
        return properties.claude() != null && properties.claude().enabled();
    }

    @Override
    public AiReply send(String model, AiPrompt prompt, IntConsumer onChars) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("max_tokens", prompt.maxTokens());
        body.put("stream", true);
        body.put("system", prompt.system());
        body.putArray("messages").addObject().put("role", "user").put("content", prompt.user());
        ObjectNode outputConfig = body.putObject("output_config");
        // 생각하는 양과 답의 길이를 정해 둔 만큼만 쓰게 해요. 낮을수록 빨라요.
        if (properties.effort() != null && !properties.effort().isBlank()) {
            outputConfig.put("effort", properties.effort());
        }
        ObjectNode format = outputConfig.putObject("format");
        format.put("type", "json_schema");
        format.set("schema", prompt.schema());

        StringBuilder text = new StringBuilder();
        int[] usage = {0, 0};
        String[] stopReason = {""};
        AiHttp.stream(
                OpenAiClient.trimSlash(properties.claude().baseUrl()) + "/v1/messages",
                Map.of("x-api-key", properties.claude().apiKey(), "anthropic-version", API_VERSION),
                objectMapper.writeValueAsString(body),
                Duration.ofSeconds(properties.timeoutSeconds()),
                objectMapper,
                event -> {
                    switch (event.path("type").asString("")) {
                        case "message_start" -> usage[0] = event.path("message").path("usage").path("input_tokens").asInt(0);
                        case "content_block_delta" -> {
                            if (event.path("delta").path("type").asString("").equals("text_delta")) {
                                text.append(event.path("delta").path("text").asString(""));
                                onChars.accept(text.length());
                            }
                        }
                        case "message_delta" -> {
                            String reason = event.path("delta").path("stop_reason").asString("");
                            if (!reason.isEmpty()) {
                                stopReason[0] = reason;
                            }
                            usage[1] = event.path("usage").path("output_tokens").asInt(usage[1]);
                        }
                        case "error" -> throw new AiCallException("error " + event.path("error").toString(), false);
                        default -> {
                            // ping, content_block_start/stop, message_stop, thinking_delta는 쓰지 않아요.
                        }
                    }
                });
        if (stopReason[0].equals("refusal") || stopReason[0].equals("max_tokens")) {
            throw new AiCallException("stop_reason " + stopReason[0], false);
        }
        if (text.isEmpty()) {
            throw new AiCallException("empty output", false);
        }
        return new AiReply(text.toString(), usage[0], usage[1]);
    }
}
