package dev.hidly.javadda.ai.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * AI 설정이에요. 공급자마다 키, 주소, 고를 수 있는 모델을 적어요. 키가 없는 공급자의 모델은 고를 수 없어요.
 * 키가 하나도 없으면 AI 없이 규칙으로 계산해요.
 *
 * @param effort   모델이 얼마나 오래 생각할지(low, medium, high). 낮을수록 빨라요. 비우면 모델의 기본값이에요.
 * @param prefetch 리포트를 다 만들면 서류 검증 세 가지와 예상 질문을 뒤에서 미리 만들어 둘지
 * @param krwPerUsd 관리자 화면에서 AI 비용을 원으로 어림할 때 쓰는 환율
 * @param logRetentionDays 관리자 화면에서 보려고 남기는 AI 입력과 답의 보관 일수. 0이면 남기지 않아요.
 */
@ConfigurationProperties(prefix = "ai")
public record AiProperties(String defaultModel, int timeoutSeconds, String effort, boolean prefetch, Double krwPerUsd, Integer logRetentionDays, Provider openai, Provider claude) {

    public int logRetentionDaysOrDefault() {
        return logRetentionDays == null ? 30 : logRetentionDays;
    }

    public record Provider(String apiKey, String baseUrl, List<Model> models) {
        public boolean enabled() {
            return apiKey != null && !apiKey.isBlank();
        }

        public List<Model> modelsOrEmpty() {
            return models == null ? List.of() : models;
        }
    }

    /**
     * @param inputPrice  입력 토큰 100만 개의 값(달러). 비우면 비용을 계산하지 않아요.
     * @param outputPrice 출력 토큰 100만 개의 값(달러)
     */
    public record Model(String id, String label, Double inputPrice, Double outputPrice) {
    }
}
