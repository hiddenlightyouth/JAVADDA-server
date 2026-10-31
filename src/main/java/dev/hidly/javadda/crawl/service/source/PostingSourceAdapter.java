package dev.hidly.javadda.crawl.service.source;

import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import dev.hidly.javadda.crawl.service.PostingExtractor;

import java.util.List;

/** 회사 채용 페이지 하나에서 공고 목록과 본문을 읽어요. 채용 페이지의 모양이 바뀌면 이 구현만 고쳐요. */
public interface PostingSourceAdapter {
    CrawlKind kind();

    /** 지금 열려 있는 공고 목록이에요. 개발 공고만 고르는 일은 부른 쪽이 해요. */
    List<RawPosting> list(CrawlSource source);

    /** 공고 본문(글자)이에요. 목록에 본문이 있었으면 그대로 돌려줘요. */
    String detail(CrawlSource source, RawPosting posting);

    /** 목록만 보고 본문을 읽어 볼 공고인지예요. 기본은 제목으로 골라요. */
    default boolean candidate(RawPosting posting) {
        return PostingExtractor.looksLikeDevPosting(posting.title());
    }
}
