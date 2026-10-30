package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.ai.data.dto.AiConfigResponseDto;
import dev.hidly.javadda.ai.data.dto.AiModelResponseDto;
import dev.hidly.javadda.ai.data.enums.AiProvider;
import dev.hidly.javadda.ai.data.exception.AiModelInvalidException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AI를 부르는 곳이에요. 모델을 고르고(X-AI-Model 헤더, 없으면 기본 모델), 프롬프트와 스키마를 붙여 보내고, 답을 타입으로 읽어요.
 * 키가 없거나 호출이 실패하면 빈 값을 돌려주고, 부른 쪽은 규칙 계산으로 넘어가요. 그래서 AI가 없어도 서비스는 돌아가요.
 * 프롬프트는 `resources/ai/prompts/이름.md`, 스키마는 `resources/ai/schemas/이름.json`에 있어요.
 */
@Slf4j
@Service
public class AiService {
    /** 요청마다 AI 모델을 고르는 헤더예요. 없으면 기본 모델이에요. */
    public static final String AI_MODEL_HEADER = "X-AI-Model";

    private final Map<AiProvider, AiClient> clients = new ConcurrentHashMap<>();
    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final AiCallRecorder recorder;
    private final Map<String, String> prompts = new ConcurrentHashMap<>();
    private final Map<String, JsonNode> schemas = new ConcurrentHashMap<>();

    public AiService(List<AiClient> clientList, AiProperties properties, ObjectMapper objectMapper, AiCallRecorder recorder) {
        clientList.forEach(client -> clients.put(client.provider(), client));
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.recorder = recorder;
    }

    public record AiModel(String id, AiProvider provider, String label) {
    }

    /** 키가 있는 공급자의 모델이에요. OpenAI 다음 Claude 순서예요. */
    public List<AiModel> availableModels() {
        List<AiModel> models = new ArrayList<>();
        addModels(models, AiProvider.OPENAI, properties.openai());
        addModels(models, AiProvider.CLAUDE, properties.claude());
        return models;
    }

    private void addModels(List<AiModel> models, AiProvider provider, AiProperties.Provider config) {
        AiClient client = clients.get(provider);
        if (config == null || client == null || !client.enabled()) {
            return;
        }
        config.modelsOrEmpty().forEach(model -> models.add(new AiModel(model.id(), provider, model.label())));
    }

    /**
     * 쓸 모델을 정해요. 고른 모델이 있으면 그 모델(목록에 없으면 400), 없으면 기본 모델, 기본 모델의 키가 없으면 쓸 수 있는 첫 모델이에요.
     * 쓸 수 있는 모델이 없으면 빈 값이에요.
     */
    public Optional<AiModel> resolve(String requested) {
        List<AiModel> models = availableModels();
        if (requested != null && !requested.isBlank()) {
            return Optional.of(models.stream()
                    .filter(model -> model.id().equals(requested.strip()))
                    .findFirst()
                    .orElseThrow(AiModelInvalidException::new));
        }
        return models.stream()
                .filter(model -> model.id().equals(properties.defaultModel()))
                .findFirst()
                .or(() -> models.stream().findFirst());
    }

    /** 아이디로 모델을 찾아요. 뒤에서 도는 일(리포트 계산)이 요청 때 고른 모델을 다시 찾을 때 써요. 없으면 기본 모델이에요. */
    public Optional<AiModel> resolveQuietly(String id) {
        List<AiModel> models = availableModels();
        return models.stream().filter(model -> model.id().equals(id)).findFirst().or(() -> resolve(null));
    }

    public AiConfigResponseDto getConfig() {
        return AiConfigResponseDto.builder()
                .defaultModel(resolve(null).map(AiModel::id).orElse(""))
                .models(availableModels().stream()
                        .map(model -> AiModelResponseDto.builder().id(model.id()).provider(model.provider()).label(model.label()).build())
                        .toList())
                .build();
    }

    /**
     * AI에 묻고 답을 type으로 읽어요. input은 JSON으로 바꿔 사용자 메시지로 보내요.
     * 모델이 없거나, 호출이나 읽기가 실패하면 빈 값이에요.
     */
    public <T> Optional<T> generate(Optional<AiModel> model, String name, Object input, Class<T> type, int maxTokens) {
        if (model.isEmpty()) {
            return Optional.empty();
        }
        AiModel target = model.get();
        AiClient client = clients.get(target.provider());
        long started = System.currentTimeMillis();
        try {
            AiPrompt prompt = new AiPrompt(name, promptOf(name), objectMapper.writeValueAsString(input), name.replace('-', '_'),
                    schemaOf(name), maxTokens);
            AiReply reply = client.send(target.id(), prompt);
            T result = objectMapper.readValue(reply.json(), type);
            recorder.record(target, name, reply.inputTokens(), reply.outputTokens(), System.currentTimeMillis() - started, null);
            return Optional.ofNullable(result);
        } catch (RuntimeException e) {
            log.warn("[generate] AI 호출 실패, 규칙으로 계산: {} {} {}", target.id(), name, e.getMessage());
            recorder.record(target, name, 0, 0, System.currentTimeMillis() - started, e.getMessage());
            return Optional.empty();
        }
    }

    private String promptOf(String name) {
        return prompts.computeIfAbsent(name, key -> read("ai/prompts/" + key + ".md"));
    }

    private JsonNode schemaOf(String name) {
        return schemas.computeIfAbsent(name, key -> objectMapper.readTree(read("ai/schemas/" + key + ".json")));
    }

    private static String read(String path) {
        try (InputStream input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("AI 자료 파일을 읽지 못했어요: " + path, e);
        }
    }
}
