package dev.hidly.javadda.report.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.service.PostingService;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.progress.service.ProgressService;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.data.enums.ReportStatus;
import dev.hidly.javadda.report.data.repository.AnalysisReportRepository;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.resume.service.ResumeService;
import dev.hidly.javadda.skill.service.SkillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

/**
 * pending 리포트를 뒤에서 계산해 done으로 바꿔요. 요청한 트랜잭션이 커밋된 뒤에 다른 스레드에서 돌아서,
 * POST /reports는 기다리지 않고 202로 바로 돌아가요. 숫자는 규칙으로 계산하고(ReportCalculator), 글은 AI가 다시 써요(ReportAiWriter).
 * AI를 부르는 동안에는 DB 트랜잭션을 잡지 않아요. 계산하다 실패하면 failed로 남겨요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportGenerator {
    private final AnalysisReportRepository analysisReportRepository;
    private final PostingService postingService;
    private final ResumeService resumeService;
    private final SkillService skillService;
    private final ReportCalculator reportCalculator;
    private final ReportAiWriter reportAiWriter;
    private final AiService aiService;
    private final TransactionTemplate transactionTemplate;
    private final ProgressService progressService;
    private final ApplicationEventPublisher eventPublisher;

    private record Snapshot(JobPosting posting, Resume resume, String aiModel, String email) {
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReportRequested(ReportRequestedEvent event) {
        Long id = event.reportId();
        Progress progress = progressService.forReport(id);
        try {
            progress.stage("preparing", 5, 10);
            Snapshot snapshot = transactionTemplate.execute(status -> analysisReportRepository.findWithDetailsById(id)
                    .map(report -> resumeService.findResume(report.getUser(), report.getResumeId())
                            .map(resume -> new Snapshot(report.getPosting(), resume, report.getAiModel(), report.getUser().getEmail()))
                            .orElse(null))
                    .orElse(null));
            if (snapshot == null) {
                log.warn("[onReportRequested] 리포트나 서류가 없어 실패 처리: {}", id);
                progress.fail();
                finish(id, null, null);
                return;
            }

            progress.stage("calculating", 10, 20);
            List<JobPosting> postings = postingService.getAllPostingEntities();
            ReportCalculator.Result result = reportCalculator.calculate(
                    snapshot.posting(), snapshot.resume(), postings, skillService.getDictionary(), "report-" + id);
            Optional<AiService.AiModel> model = snapshot.aiModel() == null ? Optional.empty() : aiService.resolveQuietly(snapshot.aiModel());
            progress.stage("writing", 20, 96);
            String summary = reportAiWriter.enrich(result, snapshot.posting(), snapshot.resume(), model, progress);
            progress.stage("saving", 96, 99);
            finish(id, result, summary);
            progress.complete();
            // 서류 검증과 예상 질문을 뒤에서 미리 만들어 두면, 탭을 열 때 기다리지 않아요.
            eventPublisher.publishEvent(new ReportCompletedEvent(id, snapshot.email(), model.map(AiService.AiModel::id).orElse(null)));
            log.info("[onReportRequested] 리포트 생성 완료: {} (적합도 {}, {})", id, result.fitScore(),
                    model.map(AiService.AiModel::id).orElse("rules"));
        } catch (RuntimeException e) {
            log.error("[onReportRequested] 리포트 생성 실패: {}", id, e);
            progress.fail();
            finish(id, null, null);
        }
    }

    /** 결과를 저장해요. result가 없으면 failed예요. 그 사이에 지워진 리포트는 그냥 넘어가요. */
    private void finish(Long id, ReportCalculator.Result result, String summary) {
        transactionTemplate.executeWithoutResult(status -> analysisReportRepository.findById(id).ifPresent(report -> {
            if (result == null) {
                report.setStatus(ReportStatus.FAILED);
                return;
            }
            report.setFitScore(result.fitScore());
            report.setSummary(summary);
            report.setBreakdown(result.breakdown());
            report.setRadar(result.radar());
            report.setGaps(result.gaps());
            report.setTrends(result.trends());
            report.setChecks(result.checks());
            report.setCourses(result.courses());
            report.setAlternatives(result.alternatives());
            report.setStatus(ReportStatus.DONE);
        }));
    }
}
