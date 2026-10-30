package dev.hidly.javadda.interview.service;

import dev.hidly.javadda.ai.service.AiProperties;
import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.report.service.ReportCompletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 리포트를 다 만들면 예상 질문을 뒤에서 만들어 둬요. 사용자가 예상 질문 탭이나 면접 연습을 열면 저장된 것을 바로 보여줘요.
 * `AI_PREFETCH=false`면 하지 않아요.
 */
@Component
@RequiredArgsConstructor
public class QuestionPrefetcher {
    private static final ExecutorService PARALLEL = Executors.newVirtualThreadPerTaskExecutor();

    private final InterviewService interviewService;
    private final AiService aiService;
    private final AiProperties properties;

    @EventListener
    public void onReportCompleted(ReportCompletedEvent event) {
        if (!properties.prefetch() || event.aiModel() == null) {
            return;
        }
        PARALLEL.execute(() -> interviewService.prefetch(event.email(), event.reportId(), aiService.resolveQuietly(event.aiModel())));
    }
}
