package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.service.CompanyService;
import dev.hidly.javadda.contest.service.ContestCrawler;
import dev.hidly.javadda.contest.service.ContestService;
import dev.hidly.javadda.crawl.data.dto.CrawlSourceResponseDto;
import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.exception.CrawlRunningException;
import dev.hidly.javadda.crawl.data.repository.CrawlSourceRepository;
import dev.hidly.javadda.posting.service.PostingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 공고와 기술 블로그, 공모전을 모으는 일을 묶어요. 정해진 시각(crawl.cron)에 돌고, 관리자가 바로 돌릴 수도 있어요.
 * 한 번에 하나만 돌고, 한 곳이 실패해도 다른 곳은 계속 모아요. AI는 서버의 기본 모델을 써요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlService {
    public enum Target { ALL, POSTINGS, BLOGS, CONTESTS, COMPANIES }

    private final CrawlSourceRepository crawlSourceRepository;
    private final CompanyService companyService;
    private final PostingCrawler postingCrawler;
    private final BlogCrawler blogCrawler;
    private final BlogOutlookWriter blogOutlookWriter;
    private final PostingService postingService;
    private final AiService aiService;
    private final CompanyClassifier companyClassifier;
    private final ContestCrawler contestCrawler;
    private final ContestService contestService;
    private final CrawlProperties properties;
    private final ThreadPoolTaskExecutor taskExecutor;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Scheduled(cron = "${crawl.cron:0 0 4 * * *}", zone = "Asia/Seoul")
    public void scheduled() {
        if (properties.enabled()) {
            runIfIdle(Target.ALL);
        }
    }

    /** 관리자가 바로 돌려요. 이미 돌고 있으면 409예요. 돌기 시작하면 바로 돌아가요. */
    public GlobalResponse<Void> start(Target target) {
        if (!running.compareAndSet(false, true)) throw new CrawlRunningException();
        enqueue(target);
        return GlobalResponse.ok();
    }

    /** 요청 스레드를 붙잡지 않게 뒤에서 돌려요. */
    public void runAsync(Target target) {
        if (running.compareAndSet(false, true)) enqueue(target);
    }

    private void enqueue(Target target) {
        try {
            taskExecutor.execute(() -> runClaimed(target));
        } catch (RuntimeException e) {
            running.set(false);
            throw e;
        }
    }

    public void runIfIdle(Target target) {
        if (running.compareAndSet(false, true)) runClaimed(target);
    }

    private void runClaimed(Target target) {
        try {
            Optional<AiService.AiModel> model = aiService.resolve(null);
            log.info("[run] 모으기 시작: {} ({})", target, model.map(AiService.AiModel::id).orElse("rules"));
            boolean collected = false;
            boolean blogAdded = false;
            for (CrawlSource source : crawlSourceRepository.findAllByEnabledTrueOrderByIdAsc()) {
                boolean blog = source.getKind().isBlog();
                if (target == Target.COMPANIES || target == Target.CONTESTS
                        || (target == Target.POSTINGS && blog) || (target == Target.BLOGS && !blog)) {
                    continue;
                }
                collected |= runSource(source, model) && !blog;
                blogAdded |= blog && source.getLastAdded() > 0;
            }
            // 공모전은 목록만 읽어서 AI를 쓰지 않아요. 모으지 않고 띄울 때(COMPANIES)도 하나도 없으면 한 번 모아요.
            if (target == Target.ALL || target == Target.CONTESTS || (target == Target.COMPANIES && contestService.isEmpty())) {
                try {
                    contestCrawler.crawl();
                } catch (RuntimeException e) {
                    log.warn("[run] 공모전 모으기 실패: {}", e.getMessage());
                }
            }
            if (target == Target.CONTESTS) {
                log.info("[run] 모으기 끝: {}", target);
                return;
            }
            if (target != Target.POSTINGS) {
                // 블로그 모으기가 끝난 뒤, 새 글이 있었거나 오래되었으면 모든 블로그를 묶은 총정리를 다시 써요.
                // 모으지 않고 띄울 때(COMPANIES)도 총정리가 없거나 오래되었으면 써요.
                try {
                    blogOutlookWriter.refreshIfNeeded(blogAdded, model);
                } catch (RuntimeException e) {
                    log.warn("[run] 블로그 총정리 쓰기 실패: {}", e.getMessage());
                }
            }
            if (collected) {
                int closed = postingService.closeSeedPostings();
                if (closed > 0) {
                    log.info("[run] 실제 공고가 모여 보기 공고 {}개를 닫았어요", closed);
                }
            }
            if (target != Target.BLOGS) {
                companyClassifier.classifyMissing(model);
            }
            log.info("[run] 모으기 끝: {}", target);
        } finally {
            running.set(false);
        }
    }

    /** 목록을 받았으면 true예요(새 공고가 없어도). */
    private boolean runSource(CrawlSource source, Optional<AiService.AiModel> model) {
        boolean board = source.getKind().isBoard();
        Optional<Company> company = board ? Optional.empty() : companyService.findCompany(source.getCompanyId());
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

    public GlobalResponse<List<CrawlSourceResponseDto>> getSources() {
        return GlobalResponse.ok(crawlSourceRepository.findAll().stream().map(CrawlSourceResponseDto::from).toList());
    }

    public boolean isRunning() {
        return running.get();
    }
}
