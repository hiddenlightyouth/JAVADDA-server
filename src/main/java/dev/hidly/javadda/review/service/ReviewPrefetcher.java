package dev.hidly.javadda.review.service;

import dev.hidly.javadda.ai.service.AiProperties;
import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.report.service.ReportCompletedEvent;
import dev.hidly.javadda.review.data.enums.DocType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 리포트를 다 만들면 서류 검증 세 가지(자기소개서, 이력서, 포트폴리오)를 뒤에서 나란히 만들어 둬요.
 * 사용자가 탭을 열면 저장된 것을 바로 보여주고, 만드는 중이면 그 진행률을 이어 보여줘요(SingleFlight). `AI_PREFETCH=false`면 하지 않아요.
 */
@Component
@RequiredArgsConstructor
public class ReviewPrefetcher {
    private static final ExecutorService PARALLEL = Executors.newVirtualThreadPerTaskExecutor();

    private final ReviewService reviewService;
    private final AiService aiService;
    private final AiProperties properties;

    @EventListener
    public void onReportCompleted(ReportCompletedEvent event) {
        if (!properties.prefetch() || event.aiModel() == null) {
            return;
        }
        Optional<AiService.AiModel> model = aiService.resolveQuietly(event.aiModel());
        Arrays.stream(DocType.values()).forEach(type ->
                PARALLEL.execute(() -> reviewService.prefetch(event.email(), event.reportId(), type, model)));
    }
}
