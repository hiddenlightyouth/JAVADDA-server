package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.ai.data.enums.AiProvider;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * OpenAI Responses API(POST /v1/responses, stream)로 불러요. 답은 Structured Outputs(text.format json_schema, strict)로 받아요.
 * response.output_text.delta를 이어 붙이고, response.completed에서 토큰 수를 읽어요.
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
    public AiReply send(String model, AiPrompt prompt, IntConsumer onChars) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("stream", true);
        ArrayNode input = body.putArray("input");
        input.addObject().put("role", "system").put("content", prompt.system());
        input.addObject().put("role", "user").put("content", prompt.user());
        ObjectNode format = body.putObject("text").putObject("format");
        format.put("type", "json_schema");
        format.put("name", prompt.schemaName());
        format.put("strict", true);
        format.set("schema", prompt.schema());
        body.put("max_output_tokens", prompt.maxTokens());
        // 생각하는 양(reasoning token)이 기다리는 시간의 대부분이라, 정해 둔 만큼만 생각하게 해요.
        if (properties.effort() != null && !properties.effort().isBlank()) {
            body.putObject("reasoning").put("effort", properties.effort());
        }

        StringBuilder text = new StringBuilder();
        int[] usage = {0, 0};
        boolean[] completed = {false};
        AiHttp.stream(
                trimSlash(properties.openai().baseUrl()) + "/v1/responses",
                Map.of("Authorization", "Bearer " + properties.openai().apiKey()),
                objectMapper.writeValueAsString(body),
                Duration.ofSeconds(properties.timeoutSeconds()),
                objectMapper,
                event -> {
                    switch (event.path("type").asString("")) {
                        case "response.output_text.delta" -> {
                            text.append(event.path("delta").asString(""));
                            onChars.accept(text.length());
                        }
                        case "response.refusal.delta", "response.refusal.done" -> throw new AiCallException("refusal", false);
                        case "response.incomplete" -> throw new AiCallException("incomplete "
                                + event.path("response").path("incomplete_details").toString(), false);
                        case "response.failed", "error" -> throw new AiCallException("failed " + event.toString(), false);
                        case "response.completed" -> {
                            completed[0] = true;
                            JsonNode tokens = event.path("response").path("usage");
                            usage[0] = tokens.path("input_tokens").asInt(0);
                            usage[1] = tokens.path("output_tokens").asInt(0);
                        }
                        default -> {
                            // 다른 이벤트(추론 요약, 항목 추가)는 쓰지 않아요.
                        }
                    }
                });
        if (!completed[0] || text.isEmpty()) {
            throw new AiCallException("stream ended without completed output", false);
        }
        return new AiReply(text.toString(), usage[0], usage[1]);
    }

    static String trimSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
