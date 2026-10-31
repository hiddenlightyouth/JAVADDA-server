package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.service.CompanyService;
import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.entity.CrawledItem;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import dev.hidly.javadda.crawl.data.repository.CrawledItemRepository;
import dev.hidly.javadda.crawl.service.source.PostingSourceAdapter;
import dev.hidly.javadda.crawl.service.source.RawPosting;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.enums.PostingSource;
import dev.hidly.javadda.posting.service.PostingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 회사 채용 페이지에서 공고를 모아요. 개발 공고로 보이는 제목만, 처음 보는 공고만 본문을 읽어 AI로 정리하고,
 * 채용 페이지에서 내려간 공고는 닫아요. 한 번에 새로 읽는 공고 수는 crawl.max-new-postings-per-source로 묶어요.
 */
@Slf4j
@Component
public class PostingCrawler {
    private final Map<dev.hidly.javadda.crawl.data.enums.CrawlKind, PostingSourceAdapter> adapters;
    private final CrawledItemRepository crawledItemRepository;
    private final PostingService postingService;
    private final PostingExtractor postingExtractor;
    private final CrawlProperties properties;
    private final Work24Properties work24;
    private final CompanyService companyService;

    public PostingCrawler(List<PostingSourceAdapter> adapterList, CrawledItemRepository crawledItemRepository,
                          PostingService postingService, PostingExtractor postingExtractor, CrawlProperties properties,
                          Work24Properties work24, CompanyService companyService) {
        this.adapters = adapterList.stream().collect(Collectors.toMap(PostingSourceAdapter::kind, Function.identity()));
        this.crawledItemRepository = crawledItemRepository;
        this.postingService = postingService;
        this.postingExtractor = postingExtractor;
        this.properties = properties;
        this.work24 = work24;
        this.companyService = companyService;
    }

    /** 새로 올린 공고 수를 돌려줘요. */
    public int crawl(CrawlSource source, Company company, Optional<AiService.AiModel> model) {
        PostingSourceAdapter adapter = adapters.get(source.getKind());
        if (adapter == null) {
            throw new CrawlException("모으는 방법이 없는 종류예요: " + source.getKind());
        }
        List<RawPosting> listed = adapter.list(source).stream()
                .filter(raw -> raw.externalId() != null && !raw.externalId().isBlank())
                .filter(raw -> PostingExtractor.looksLikeDevPosting(raw.title()))
                .toList();
        Map<String, CrawledItem> seen = crawledItemRepository.findAllBySourceId(source.getId()).stream()
                .collect(Collectors.toMap(CrawledItem::getExternalId, Function.identity(), (a, b) -> a));

        Set<String> openIds = new HashSet<>();
        Map<String, String> urls = new java.util.HashMap<>();
        for (RawPosting raw : listed) {
            CrawledItem item = seen.get(raw.externalId());
            if (item != null && item.getPostingId() != null) {
                openIds.add(item.getPostingId());
                urls.put(item.getPostingId(), raw.url());
            }
        }
        // 채용 페이지가 공고 주소를 바꿨을 수 있어서, 이미 올린 공고의 원문 주소를 늘 새로 맞춰요.
        postingService.refreshUrls(urls);

        int added = 0;
        int read = 0;
        for (RawPosting raw : listed) {
            if (seen.containsKey(raw.externalId()) || read >= properties.maxNewPostingsPerSource()) {
                continue;
            }
            read++;
            pause();
            String detail;
            try {
                detail = adapter.detail(source, raw);
            } catch (RuntimeException e) {
                // 본문을 못 읽었으면 다음에 다시 읽게 기록하지 않아요.
                log.warn("[crawl] 공고 본문을 읽지 못함: {} {} {}", company.getId(), raw.externalId(), e.getMessage());
                continue;
            }
            Optional<PostingExtractor.Extracted> extracted = postingExtractor.extract(company.getName(), raw, detail, model);
            String postingId = null;
            if (extracted.isPresent()) {
                postingId = postingIdOf(company.getId(), raw.externalId());
                postingService.saveCrawledPosting(toPosting(postingId, raw, extracted.get(), PostingSource.COMPANY), company.getId());
                openIds.add(postingId);
                added++;
            }
            crawledItemRepository.save(CrawledItem.builder()
                    .sourceId(source.getId())
                    .externalId(raw.externalId())
                    .postingId(postingId)
                    .seenAt(LocalDateTime.now())
                    .build());
        }

        // 목록을 하나도 못 받았으면 사이트가 바뀌었을 수 있어서 공고를 닫지 않아요.
        if (!listed.isEmpty()) {
            int closed = postingService.syncCrawledPostings(company.getId(), openIds);
            log.info("[crawl] {} 공고 {}개 중 새로 {}개, 닫음 {}개", company.getId(), listed.size(), added, closed);
        }
        return added;
    }

    /**
     * 고용24처럼 여러 기업이 모인 출처에서 공고를 모아요. 기업은 공고를 올릴 때 만들어서, 버린 공고의 기업은 생기지 않아요.
     * 새로 올린 공고 수를 돌려줘요.
     */
    public int crawlBoard(CrawlSource source, Optional<AiService.AiModel> model) {
        PostingSourceAdapter adapter = adapters.get(source.getKind());
        if (adapter == null) {
            throw new CrawlException("모으는 방법이 없는 종류예요: " + source.getKind());
        }
        List<RawPosting> listed = adapter.list(source).stream()
                .filter(raw -> raw.employer() != null && adapter.candidate(raw))
                .toList();
        Map<String, CrawledItem> seen = crawledItemRepository.findAllBySourceId(source.getId()).stream()
                .collect(Collectors.toMap(CrawledItem::getExternalId, Function.identity(), (a, b) -> a));

        boolean alio = source.getKind() == CrawlKind.ALIO;
        PostingSource boardSource = alio ? PostingSource.PUBLIC : PostingSource.WORKNET;
        String idPrefix = alio ? "alio" : "w24";
        int added = 0;
        int read = 0;
        for (RawPosting raw : listed) {
            if (seen.containsKey(raw.externalId()) || read >= work24.maxNewPostings()) {
                continue;
            }
            // 공공기관 공고는 공채속보와 겹쳐요. 같은 기관의 같은 제목이 이미 열려 있으면 AI를 쓰지 않고 넘겨요.
            if (postingService.hasOpenPosting(CompanyService.boardCompanyId(raw.employer()), raw.title())) {
                crawledItemRepository.save(CrawledItem.builder().sourceId(source.getId()).externalId(raw.externalId())
                        .seenAt(LocalDateTime.now()).build());
                continue;
            }
            pause();
            String detail;
            try {
                detail = adapter.detail(source, raw);
            } catch (RuntimeException e) {
                log.warn("[crawlBoard] 공고 본문을 읽지 못함: {} {}", raw.externalId(), e.getMessage());
                continue;
            }
            // 본문이 비어 있으면 개발 공고가 아니에요. AI를 쓰지 않고 읽은 것으로만 남겨요.
            Optional<PostingExtractor.Extracted> extracted = Optional.empty();
            if (detail != null && !detail.isBlank()) {
                read++;
                extracted = postingExtractor.extract(raw.employer().name(), raw, detail, model);
            }
            String postingId = null;
            if (extracted.isPresent()) {
                String companyId = companyService.ensureBoardCompany(raw.employer(), raw.url());
                postingId = postingIdOf(idPrefix, raw.externalId());
                postingService.saveCrawledPosting(toPosting(postingId, raw, extracted.get(), boardSource), companyId);
                added++;
            }
            crawledItemRepository.save(CrawledItem.builder()
                    .sourceId(source.getId())
                    .externalId(raw.externalId())
                    .postingId(postingId)
                    .seenAt(LocalDateTime.now())
                    .build());
        }
        int closed = postingService.closeExpiredBoardPostings(work24.maxOpenDays());
        log.info("[crawlBoard] {} 공고 {}개 중 새로 {}개, 닫음 {}개", source.getKind(), listed.size(), added, closed);
        return added;
    }

    private static JobPosting toPosting(String id, RawPosting raw, PostingExtractor.Extracted extracted, PostingSource source) {
        return JobPosting.builder()
                .id(id)
                .title(raw.title().length() <= 255 ? raw.title() : raw.title().substring(0, 255))
                .family(extracted.family())
                .career(extracted.career())
                .location(trim(extracted.location(), 100))
                .postedAt(raw.postedAt() == null ? LocalDateTime.now() : raw.postedAt())
                .deadline(extracted.deadline())
                .required(extracted.required())
                .preferred(extracted.preferred())
                .summary(trim(extracted.summary(), 1000))
                .source(source)
                .url(trim(raw.url(), 1000))
                .build();
    }

    static String postingIdOf(String companyId, String externalId) {
        String id = companyId + "-" + externalId.replaceAll("[^A-Za-z0-9-]", "");
        return id.length() <= 100 ? id : id.substring(0, 100);
    }

    private static String trim(String value, int max) {
        String text = value == null ? "" : value;
        return text.length() <= max ? text : text.substring(0, max);
    }

    private void pause() {
        try {
            Thread.sleep(properties.requestDelayMs());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
