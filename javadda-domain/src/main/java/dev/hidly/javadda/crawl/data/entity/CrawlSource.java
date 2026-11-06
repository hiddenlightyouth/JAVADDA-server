package dev.hidly.javadda.crawl.data.entity;

import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 공고나 블로그 글을 모으는 곳 하나예요. 마지막으로 모은 결과를 같이 적어요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "crawl_source")
public class CrawlSource {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String companyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CrawlKind kind;

    /** 블로그면 피드 주소, Greenhouse와 GreetingHR이면 보드 이름이에요. 나머지는 비어 있어요. */
    @Column(length = 500)
    private String target;

    /** 블로그를 어디서 운영하는지(토스 테크, 미디엄). 블로그 요약이 없을 때 새로 만들며 써요. */
    @Column(length = 100)
    private String label;

    private boolean enabled;

    private LocalDateTime lastRunAt;

    /** 마지막에 새로 더한 공고나 글 수 */
    private int lastAdded;

    @Column(length = 500)
    private String lastError;
}
