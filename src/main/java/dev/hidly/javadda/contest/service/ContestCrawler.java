package dev.hidly.javadda.contest.service;

import dev.hidly.javadda.contest.service.source.ContestSource;
import dev.hidly.javadda.contest.service.source.RawContest;
import dev.hidly.javadda.crawl.service.CrawlProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 공모전 사이트 네 곳의 목록을 읽어 저장해요. 공고와 블로그처럼 매일 새벽 모으기(CrawlService)가 부르고,
 * 한 사이트가 실패해도 나머지는 계속 읽어요. 목록만 읽어서 AI는 쓰지 않아요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContestCrawler {
    private final List<ContestSource> sources;
    private final ContestService contestService;
    private final CrawlProperties properties;

    /** 새로 저장한 공모전 수예요. */
    public int crawl() {
        List<RawContest> raws = new ArrayList<>();
        for (ContestSource source : sources) {
            try {
                List<RawContest> listed = source.list(this::pause);
                log.info("[crawl] 공모전 {}: {}개", source.site(), listed.size());
                raws.addAll(listed);
            } catch (RuntimeException e) {
                log.warn("[crawl] 공모전 모으기 실패: {} {}", source.site(), e.getMessage());
            }
        }
        int added = contestService.saveAll(raws);
        int removed = contestService.removeStale();
        log.info("[crawl] 공모전 더함 {}개, 지움 {}개", added, removed);
        return added;
    }

    private void pause() {
        try {
            Thread.sleep(properties.requestDelayMs());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
