package dev.hidly.javadda.crawl.data.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 한 번 읽은 공고예요. 개발 공고가 아니라서 버린 것도 남겨서 다음에 AI로 다시 읽지 않아요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "crawled_item", uniqueConstraints = @UniqueConstraint(columnNames = {"source_id", "external_id"}))
public class CrawledItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "external_id", nullable = false, length = 100)
    private String externalId;

    /** 서비스에 올린 공고의 아이디. 버렸으면 비어 있어요. */
    @Column(length = 100)
    private String postingId;

    @Column(nullable = false)
    private LocalDateTime seenAt;
}
