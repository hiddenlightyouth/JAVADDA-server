package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.ai.data.entity.AiCall;
import dev.hidly.javadda.ai.data.repository.AiCallRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** AI 호출 기록을 남겨요. 기록이 실패해도 본래 일은 계속해요. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiCallRecorder {
    private final AiCallRepository aiCallRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AiService.AiModel model, String purpose, int inputTokens, int outputTokens, long latencyMs, String error) {
        try {
            aiCallRepository.save(AiCall.builder()
                    .provider(model.provider())
                    .model(model.id())
                    .purpose(purpose)
                    .inputTokens(inputTokens)
                    .outputTokens(outputTokens)
                    .latencyMs(latencyMs)
                    .success(error == null)
                    .error(error == null ? null : error.substring(0, Math.min(500, error.length())))
                    .createdAt(LocalDateTime.now())
                    .build());
        } catch (RuntimeException e) {
            log.warn("[record] AI 호출 기록 실패: {}", e.getMessage());
        }
    }
}
