package dev.hidly.javadda.ai.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * AI 설정이에요. 공급자마다 키, 주소, 고를 수 있는 모델을 적어요. 키가 없는 공급자의 모델은 고를 수 없어요.
 * 키가 하나도 없으면 AI 없이 규칙으로 계산해요.
 */
@ConfigurationProperties(prefix = "ai")
public record AiProperties(String defaultModel, int timeoutSeconds, Provider openai, Provider claude) {

    public record Provider(String apiKey, String baseUrl, List<Model> models) {
        public boolean enabled() {
            return apiKey != null && !apiKey.isBlank();
        }

        public List<Model> modelsOrEmpty() {
            return models == null ? List.of() : models;
        }
    }

    public record Model(String id, String label) {
    }
}
