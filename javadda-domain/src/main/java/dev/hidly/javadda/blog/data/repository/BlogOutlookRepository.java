package dev.hidly.javadda.blog.data.repository;

import dev.hidly.javadda.blog.data.entity.BlogOutlook;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlogOutlookRepository extends JpaRepository<BlogOutlook, Long> {
}
