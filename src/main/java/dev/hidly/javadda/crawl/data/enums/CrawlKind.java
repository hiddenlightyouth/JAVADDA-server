package dev.hidly.javadda.crawl.data.enums;

/** 모으는 곳의 종류예요. 블로그는 RSS나 Atom, 공고는 회사마다 채용 페이지의 API가 달라서 종류를 나눠요. */
public enum CrawlKind {
    BLOG_RSS,
    GREENHOUSE,
    TOSS,
    KAKAO,
    WOOWA,
    NAVER,
    LINE,
    GREETING,
    WORK24,
    ALIO;

    public boolean isBlog() {
        return this == BLOG_RSS;
    }

    /** 한 곳에서 여러 기업의 공고가 오는 출처예요. 기업은 공고마다 정해져서 출처에 기업이 없어요. */
    public boolean isBoard() {
        return this == WORK24 || this == ALIO;
    }
}
