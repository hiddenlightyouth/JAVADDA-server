package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.infra.ai.AiProperties;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.stream.Stream;

/** 설정에 적은 모델 단가로 AI 호출 비용(달러)을 어림해요. 키가 없는 공급자의 모델도 지난 기록을 계산하려고 찾아요. */
@Component
@RequiredArgsConstructor
public class AiPricing {
    private static final double DEFAULT_KRW_PER_USD = 1400;
    private final AiProperties properties;

    /** input, output은 토큰 100만 개당 달러이고, 적지 않았으면 null이에요. */
    public record Price(String provider, String label, Double input, Double output) {
        public Double cost(long inputTokens, long outputTokens) {
            if (input == null || output == null) return null;
            return (inputTokens * input + outputTokens * output) / 1_000_000d;
        }
    }

    public Optional<Price> of(String modelId) {
        return Stream.of(provider("OPENAI", properties.openai()), provider("CLAUDE", properties.claude()))
                .flatMap(s -> s)
                .filter(p -> p.model().id().equals(modelId))
                .findFirst()
                .map(p -> new Price(p.provider(), p.model().label(), p.model().inputPrice(), p.model().outputPrice()));
    }

    /** 단가를 모르면 null이에요. */
    public Double cost(String modelId, long inputTokens, long outputTokens) {
        return of(modelId).map(p -> p.cost(inputTokens, outputTokens)).orElse(null);
    }

    public double krwPerUsd() {
        Double rate = properties.krwPerUsd();
        return rate == null || rate <= 0 ? DEFAULT_KRW_PER_USD : rate;
    }

    private record Entry(String provider, AiProperties.Model model) {}

    private Stream<Entry> provider(String name, AiProperties.Provider provider) {
        return provider == null ? Stream.empty() : provider.modelsOrEmpty().stream().map(m -> new Entry(name, m));
    }
}
