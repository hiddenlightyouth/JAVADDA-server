package dev.hidly.javadda.batch.cleanup;

import dev.hidly.javadda.infra.ai.AiProperties;

import dev.hidly.javadda.ai.data.repository.AiCallContentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 남겨 둔 AI 입력과 답을 보관 기간이 지나면 매일 새벽에 지워요. 호출 기록(토큰, 비용)은 그대로 둬요. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiCallContentCleaner {
    private final AiCallContentRepository contents;
    private final AiProperties properties;

    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Seoul")
    @Transactional
    public void clean() {
        int deleted = contents.deleteOlderThan(LocalDateTime.now().minusDays(Math.max(1, properties.logRetentionDaysOrDefault())));
        if (deleted > 0) log.info("[clean] 보관 기간이 지난 AI 입력과 답 {}건을 지웠어요", deleted);
    }
}
