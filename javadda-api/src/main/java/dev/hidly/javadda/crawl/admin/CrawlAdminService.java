package dev.hidly.javadda.crawl.admin;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.crawl.data.dto.CrawlSourceResponseDto;
import dev.hidly.javadda.crawl.data.repository.CrawlSourceRepository;
import dev.hidly.javadda.crawl.signal.CrawlSignal;
import dev.hidly.javadda.crawl.signal.CrawlTarget;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** 관리자의 모으기 버튼이에요. 모으기는 배치 앱이 하고, API는 Redis에 요청을 남기고 상태를 읽기만 해요. */
@Service
@RequiredArgsConstructor
public class CrawlAdminService {
    private final CrawlSignal signal;
    private final CrawlSourceRepository crawlSourceRepository;

    /** 이미 돌고 있거나 배치가 아직 집어 가지 않은 요청이 있으면 409예요. */
    public GlobalResponse<Void> start(CrawlTarget target) {
        signal.request(target);
        return GlobalResponse.ok();
    }

    public GlobalResponse<Map<String, Boolean>> status() {
        return GlobalResponse.ok(Map.of("running", signal.isBusy()));
    }

    @Transactional(readOnly = true)
    public GlobalResponse<List<CrawlSourceResponseDto>> getSources() {
        return GlobalResponse.ok(crawlSourceRepository.findAll().stream().map(CrawlSourceResponseDto::from).toList());
    }
}
