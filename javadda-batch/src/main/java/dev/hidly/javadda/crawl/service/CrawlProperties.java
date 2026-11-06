package dev.hidly.javadda.crawl.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 공고와 기술 블로그를 모으는 설정이에요.
 *
 * @param enabled                  정해진 시각에 모을지
 * @param cron                     모으는 시각(기본 매일 새벽 4시)
 * @param onStartup                서버를 띄울 때 한 번 모을지
 * @param maxNewPostingsPerSource  한 번에 새로 읽을 공고 수(출처마다). AI 비용을 묶어요
 * @param maxNewPostsPerBlog       한 번에 새로 요약할 블로그 글 수(블로그마다)
 * @param requestDelayMs           같은 사이트에 요청을 보내는 간격
 */
@ConfigurationProperties(prefix = "crawl")
public record CrawlProperties(boolean enabled, String cron, boolean onStartup, int maxNewPostingsPerSource,
                              int maxNewPostsPerBlog, long requestDelayMs) {
}
