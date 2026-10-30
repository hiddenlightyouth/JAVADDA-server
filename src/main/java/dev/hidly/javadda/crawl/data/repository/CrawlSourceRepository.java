package dev.hidly.javadda.crawl.data.repository;

import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrawlSourceRepository extends JpaRepository<CrawlSource, Long> {
    List<CrawlSource> findAllByEnabledTrueOrderByIdAsc();
}
