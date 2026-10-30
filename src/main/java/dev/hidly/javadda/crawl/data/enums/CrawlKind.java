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
    GREETING;

    public boolean isBlog() {
        return this == BLOG_RSS;
    }
}
