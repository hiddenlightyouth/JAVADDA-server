package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.ai.data.enums.AiProvider;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.util.Map;

/**
 * Claude Messages API(POST /v1/messages)로 불러요. 답은 Structured Outputs(output_config.format json_schema)로 받아요.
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
    public AiReply send(String model, AiPrompt prompt) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("max_tokens", prompt.maxTokens());
        body.put("system", prompt.system());
        body.putArray("messages").addObject().put("role", "user").put("content", prompt.user());
        ObjectNode format = body.putObject("output_config").putObject("format");
        format.put("type", "json_schema");
        format.set("schema", prompt.schema());

        String raw = AiHttp.post(
                OpenAiClient.trimSlash(properties.claude().baseUrl()) + "/v1/messages",
                Map.of("x-api-key", properties.claude().apiKey(), "anthropic-version", API_VERSION),
                objectMapper.writeValueAsString(body),
                Duration.ofSeconds(properties.timeoutSeconds()));

        JsonNode response = objectMapper.readTree(raw);
        String stopReason = response.path("stop_reason").asString("");
        if (stopReason.equals("refusal") || stopReason.equals("max_tokens")) {
            throw new AiCallException("stop_reason " + stopReason, false);
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode content : response.path("content")) {
            if (content.path("type").asString("").equals("text")) {
                text.append(content.path("text").asString(""));
            }
        }
        if (text.isEmpty()) {
            throw new AiCallException("empty output", false);
        }
        JsonNode usage = response.path("usage");
        return new AiReply(text.toString(), usage.path("input_tokens").asInt(0), usage.path("output_tokens").asInt(0));
    }
}
