package dev.hidly.javadda.crawl.service.source;

import java.time.LocalDateTime;

/**
 * 채용 페이지에서 읽은 공고 하나예요. 본문(detail)이 목록에 같이 오면 채우고, 아니면 비워 두고 상세를 따로 읽어요.
 *
 * @param externalId 그 채용 페이지의 공고 아이디
 * @param deadline   마감. 상시 채용이면 null이에요
 * @param employer   여러 기업이 모인 출처(고용24)에서 이 공고를 낸 기업이에요. 회사 채용 페이지면 null이에요
 */
public record RawPosting(String externalId, String title, String url, LocalDateTime postedAt, LocalDateTime deadline,
                         String location, String detail, Employer employer) {

    /**
     * @param key      기업을 가려내는 값(사업자등록번호). 없으면 기업 이름으로 가려내요
     * @param name     기업 이름
     * @param industry 업종
     */
    public record Employer(String key, String name, String industry) {
    }

    public RawPosting(String externalId, String title, String url, LocalDateTime postedAt, LocalDateTime deadline,
                      String location, String detail) {
        this(externalId, title, url, postedAt, deadline, location, detail, null);
    }
}
