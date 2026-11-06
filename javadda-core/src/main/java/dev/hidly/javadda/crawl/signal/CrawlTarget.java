package dev.hidly.javadda.crawl.signal;

/** 무엇을 모을지예요. COMPANIES는 모으지 않고 기업 분류와 블로그 총정리만 챙길 때 써요(배치를 띄울 때). */
public enum CrawlTarget {
    ALL, POSTINGS, BLOGS, CONTESTS, COMPANIES
}
