package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.ai.data.enums.AiProvider;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.util.Map;

/**
 * OpenAI Responses API(POST /v1/responses)로 불러요. 답은 Structured Outputs(text.format json_schema, strict)로 받아요.
 */
@Component
public class OpenAiClient implements AiClient {
    private final AiProperties properties;
    private final ObjectMapper objectMapper;

    public OpenAiClient(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public AiProvider provider() {
        return AiProvider.OPENAI;
    }

    @Override
    public boolean enabled() {
        return properties.openai() != null && properties.openai().enabled();
    }

    @Override
    public AiReply send(String model, AiPrompt prompt) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        ArrayNode input = body.putArray("input");
        input.addObject().put("role", "system").put("content", prompt.system());
        input.addObject().put("role", "user").put("content", prompt.user());
        ObjectNode format = body.putObject("text").putObject("format");
        format.put("type", "json_schema");
        format.put("name", prompt.schemaName());
        format.put("strict", true);
        format.set("schema", prompt.schema());
        body.put("max_output_tokens", prompt.maxTokens());

        String raw = AiHttp.post(
                trimSlash(properties.openai().baseUrl()) + "/v1/responses",
                Map.of("Authorization", "Bearer " + properties.openai().apiKey()),
                objectMapper.writeValueAsString(body),
                Duration.ofSeconds(properties.timeoutSeconds()));

        JsonNode response = objectMapper.readTree(raw);
        String status = response.path("status").asString("");
        if (!status.isEmpty() && !status.equals("completed")) {
            throw new AiCallException("status " + status + " " + response.path("incomplete_details").toString(), false);
        }
        String text = null;
        for (JsonNode item : response.path("output")) {
            if (!item.path("type").asString("").equals("message")) {
                continue;
            }
            for (JsonNode content : item.path("content")) {
                String type = content.path("type").asString("");
                if (type.equals("refusal")) {
                    throw new AiCallException("refusal", false);
                }
                if (type.equals("output_text")) {
                    text = content.path("text").asString("");
                }
            }
        }
        if (text == null || text.isBlank()) {
            throw new AiCallException("empty output", false);
        }
        JsonNode usage = response.path("usage");
        return new AiReply(text, usage.path("input_tokens").asInt(0), usage.path("output_tokens").asInt(0));
    }

    static String trimSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
