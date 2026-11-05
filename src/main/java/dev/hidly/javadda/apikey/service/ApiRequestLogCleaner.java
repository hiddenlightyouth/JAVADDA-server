package dev.hidly.javadda.apikey.service;

import dev.hidly.javadda.apikey.data.repository.ApiRequestLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** API 호출 기록은 1년(365일) 동안 두고 매일 새벽에 지난 것을 지워요. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApiRequestLogCleaner {
    public static final int RETENTION_DAYS = 365;
    private final ApiRequestLogRepository logs;

    @Scheduled(cron = "0 40 3 * * *", zone = "Asia/Seoul")
    @Transactional
    public void clean() {
        int deleted = logs.deleteOlderThan(LocalDateTime.now().minusDays(RETENTION_DAYS));
        if (deleted > 0) log.info("[clean] 1년이 지난 API 호출 기록 {}건을 지웠어요", deleted);
    }
}
