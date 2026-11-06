package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.contest.crawl.ContestCrawler;
import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.repository.CrawlSourceRepository;
import dev.hidly.javadda.crawl.signal.CrawlSignal;
import dev.hidly.javadda.crawl.signal.CrawlTarget;
import dev.hidly.javadda.crawl.store.CompanyStore;
import dev.hidly.javadda.crawl.store.ContestStore;
import dev.hidly.javadda.crawl.store.PostingStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 공고와 기술 블로그, 공모전을 모으는 일을 묶어요. 배치 앱에서만 돌아요.
 * 정해진 시각(crawl.cron)에 돌고, 관리자가 API로 남긴 요청(CrawlSignal)을 몇 초마다 읽어 돌려요.
 * 한 번에 하나만 돌고(이 프로세스 안에서는 running, 여러 배치 사이에서는 Redis 잠금), 한 곳이 실패해도 다른 곳은 계속 모아요.
 * AI는 서버의 기본 모델을 써요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlService {
    private static final String OWNER = ManagementFactory.getRuntimeMXBean().getName();

    private final CrawlSourceRepository crawlSourceRepository;
    private final CompanyStore companyStore;
    private final PostingCrawler postingCrawler;
    private final BlogCrawler blogCrawler;
    private final BlogOutlookWriter blogOutlookWriter;
    private final PostingStore postingStore;
    private final AiService aiService;
    private final CompanyClassifier companyClassifier;
    private final ContestCrawler contestCrawler;
    private final ContestStore contestStore;
    private final CrawlProperties properties;
    private final CrawlSignal signal;
    private final ThreadPoolTaskExecutor taskExecutor;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Scheduled(cron = "${crawl.cron:0 0 4 * * *}", zone = "Asia/Seoul")
    public void scheduled() {
        if (properties.enabled()) {
            runAsync(CrawlTarget.ALL);
        }
    }

    /** 관리자가 API로 남긴 요청을 읽어요. 이미 돌고 있으면 읽지 않고 두어요(API는 그동안 409를 줘요). */
    @Scheduled(fixedDelayString = "${crawl.poll-ms:5000}", initialDelayString = "${crawl.poll-ms:5000}")
    public void pollRequest() {
        if (running.get()) {
            return;
        }
        try {
            signal.takeRequest().ifPresent(target -> {
                log.info("[pollRequest] 관리자가 남긴 모으기 요청: {}", target);
                runAsync(target);
            });
        } catch (RuntimeException e) {
            log.warn("[pollRequest] 모으기 요청을 읽지 못함: {}", e.getMessage());
        }
    }

    /** 도는 동안 Redis 잠금을 늘려요. 배치가 죽으면 늘리지 못해 잠시 뒤 풀려요. */
    @Scheduled(fixedDelay = 30_000)
    public void heartbeat() {
        if (running.get()) {
            try {
                signal.extend();
            } catch (RuntimeException e) {
                log.warn("[heartbeat] 모으기 잠금을 늘리지 못함: {}", e.getMessage());
            }
        }
    }

    /** 스케줄러 스레드를 붙잡지 않게 뒤에서 돌려요. 이미 돌고 있으면 아무것도 하지 않아요. */
    public boolean runAsync(CrawlTarget target) {
        if (!running.compareAndSet(false, true)) {
            return false;
        }
        try {
            taskExecutor.execute(() -> runClaimed(target));
            return true;
        } catch (RuntimeException e) {
            running.set(false);
            throw e;
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    void runClaimed(CrawlTarget target) {
        try {
            if (!signal.acquire(OWNER)) {
                log.info("[run] 다른 배치가 모으는 중이라 건너뛰어요: {}", target);
                return;
            }
        } catch (RuntimeException e) {
            // Redis에 닿지 못해도 모으기는 해요. 배치는 보통 하나라서 겹칠 일이 드물어요.
            log.warn("[run] 모으기 잠금을 잡지 못했지만 계속해요: {}", e.getMessage());
        }
        try {
            Optional<AiService.AiModel> model = aiService.resolve(null);
            log.info("[run] 모으기 시작: {} ({})", target, model.map(AiService.AiModel::id).orElse("rules"));
            boolean collected = false;
            boolean blogAdded = false;
            for (CrawlSource source : crawlSourceRepository.findAllByEnabledTrueOrderByIdAsc()) {
                boolean blog = source.getKind().isBlog();
                if (target == CrawlTarget.COMPANIES || target == CrawlTarget.CONTESTS
                        || (target == CrawlTarget.POSTINGS && blog) || (target == CrawlTarget.BLOGS && !blog)) {
                    continue;
                }
                collected |= runSource(source, model) && !blog;
                blogAdded |= blog && source.getLastAdded() > 0;
            }
            // 공모전은 목록만 읽어서 AI를 쓰지 않아요. 모으지 않고 띄울 때(COMPANIES)도 하나도 없으면 한 번 모아요.
            if (target == CrawlTarget.ALL || target == CrawlTarget.CONTESTS || (target == CrawlTarget.COMPANIES && contestStore.isEmpty())) {
                try {
                    contestCrawler.crawl();
                } catch (RuntimeException e) {
                    log.warn("[run] 공모전 모으기 실패: {}", e.getMessage());
                }
            }
            if (target == CrawlTarget.CONTESTS) {
                log.info("[run] 모으기 끝: {}", target);
                return;
            }
            if (target != CrawlTarget.POSTINGS) {
                // 블로그 모으기가 끝난 뒤, 새 글이 있었거나 오래되었으면 모든 블로그를 묶은 총정리를 다시 써요.
                // 모으지 않고 띄울 때(COMPANIES)도 총정리가 없거나 오래되었으면 써요.
                try {
                    blogOutlookWriter.refreshIfNeeded(blogAdded, model);
                } catch (RuntimeException e) {
                    log.warn("[run] 블로그 총정리 쓰기 실패: {}", e.getMessage());
                }
            }
            if (collected) {
                int closed = postingStore.closeSeedPostings();
                if (closed > 0) {
                    log.info("[run] 실제 공고가 모여 보기 공고 {}개를 닫았어요", closed);
                }
            }
            if (target != CrawlTarget.BLOGS) {
                companyClassifier.classifyMissing(model);
            }
            log.info("[run] 모으기 끝: {}", target);
        } finally {
            running.set(false);
            try {
                signal.release();
            } catch (RuntimeException e) {
                log.warn("[run] 모으기 잠금을 풀지 못함: {}", e.getMessage());
            }
        }
    }

    /** 목록을 받았으면 true예요(새 공고가 없어도). */
    private boolean runSource(CrawlSource source, Optional<AiService.AiModel> model) {
        boolean board = source.getKind().isBoard();
        Optional<Company> company = board ? Optional.empty() : companyStore.findCompany(source.getCompanyId());
        if (!board && company.isEmpty()) {
            log.warn("[runSource] 없는 기업의 출처예요: {}", source.getCompanyId());
            return false;
        }
        int added = 0;
        String error = null;
        try {
            if (board) {
                added = postingCrawler.crawlBoard(source, model);
            } else {
                added = source.getKind().isBlog()
                        ? blogCrawler.crawl(source, company.get(), model)
                        : postingCrawler.crawl(source, company.get(), model);
            }
        } catch (RuntimeException e) {
            error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            log.warn("[runSource] 모으기 실패: {} {} {}", source.getCompanyId(), source.getKind(), error);
        }
        source.setLastRunAt(LocalDateTime.now());
        source.setLastAdded(added);
        source.setLastError(error == null ? null : error.substring(0, Math.min(500, error.length())));
        crawlSourceRepository.updateResult(source.getId(), source.getLastRunAt(), source.getLastAdded(), source.getLastError());
        return error == null;
    }
}
