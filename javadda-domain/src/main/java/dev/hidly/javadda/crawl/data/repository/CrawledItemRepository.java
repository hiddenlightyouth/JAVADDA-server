package dev.hidly.javadda.crawl.data.repository;

import dev.hidly.javadda.crawl.data.entity.CrawledItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrawledItemRepository extends JpaRepository<CrawledItem, Long> {
    List<CrawledItem> findAllBySourceId(Long sourceId);
}
