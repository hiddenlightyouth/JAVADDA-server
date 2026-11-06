package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.infra.ai.AiProperties;

import dev.hidly.javadda.ai.data.entity.AiCall;
import dev.hidly.javadda.ai.data.entity.AiCallContent;
import dev.hidly.javadda.ai.data.repository.AiCallContentRepository;
import dev.hidly.javadda.ai.data.repository.AiCallRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** AI 호출 기록을 남겨요. 보관 일수가 0보다 크면 보낸 입력과 받은 답도 따로 남겨요. 기록이 실패해도 본래 일은 계속해요. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiCallRecorder {
    /** 너무 긴 글은 이만큼만 남겨요. */
    private static final int MAX_CHARS = 200_000;
    private final AiCallRepository aiCallRepository;
    private final AiCallContentRepository contentRepository;
    private final AiProperties properties;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AiService.AiModel model, String purpose, int inputTokens, int outputTokens, long latencyMs, String error,
                       String input, String output) {
        try {
            LocalDateTime now = LocalDateTime.now();
            AiCall call = aiCallRepository.save(AiCall.builder()
                    .provider(model.provider())
                    .model(model.id())
                    .purpose(purpose)
                    .inputTokens(inputTokens)
                    .outputTokens(outputTokens)
                    .latencyMs(latencyMs)
                    .success(error == null)
                    .error(error == null ? null : error.substring(0, Math.min(500, error.length())))
                    .createdAt(now)
                    .build());
            if (properties.logRetentionDaysOrDefault() > 0 && (input != null || output != null)) {
                contentRepository.save(AiCallContent.builder().callId(call.getId()).input(cut(input)).output(cut(output)).createdAt(now).build());
            }
        } catch (RuntimeException e) {
            log.warn("[record] AI 호출 기록 실패: {}", e.getMessage());
        }
    }

    private static String cut(String text) {
        return text == null || text.length() <= MAX_CHARS ? text : text.substring(0, MAX_CHARS);
    }
}
