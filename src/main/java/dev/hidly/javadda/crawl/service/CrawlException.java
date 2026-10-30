package dev.hidly.javadda.crawl.service;

/** 한 곳을 모으다 실패했어요. 그 출처만 건너뛰고 다른 곳은 계속 모아요. */
public class CrawlException extends RuntimeException {
    public CrawlException(String message) {
        super(message);
    }
}
