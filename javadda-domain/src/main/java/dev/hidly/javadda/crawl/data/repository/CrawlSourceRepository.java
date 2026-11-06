package dev.hidly.javadda.crawl.data.repository;

import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface CrawlSourceRepository extends JpaRepository<CrawlSource, Long> {
    List<CrawlSource> findAllByEnabledTrueOrderByIdAsc();

    /** 수집 중 바꾼 활성화 설정을 덮어쓰지 않고 결과 필드만 저장해요. */
    @Modifying
    @Transactional
    @Query("update CrawlSource s set s.lastRunAt = :at, s.lastAdded = :added, s.lastError = :error where s.id = :id")
    void updateResult(Long id, LocalDateTime at, int added, String error);

    @Modifying
    @Transactional
    @Query("update CrawlSource s set s.enabled = :enabled where s.id = :id")
    int updateEnabled(Long id, boolean enabled);

    boolean existsByCompanyIdAndKind(String companyId, CrawlKind kind);
}
