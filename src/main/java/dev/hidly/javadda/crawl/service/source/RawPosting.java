package dev.hidly.javadda.crawl.service.source;

import java.time.LocalDateTime;

/**
 * 채용 페이지에서 읽은 공고 하나예요. 본문(detail)이 목록에 같이 오면 채우고, 아니면 비워 두고 상세를 따로 읽어요.
 *
 * @param externalId 그 채용 페이지의 공고 아이디
 * @param deadline   마감. 상시 채용이면 null이에요
 */
public record RawPosting(String externalId, String title, String url, LocalDateTime postedAt, LocalDateTime deadline,
                         String location, String detail) {
}
