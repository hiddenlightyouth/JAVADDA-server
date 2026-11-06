package dev.hidly.javadda.ai.data.repository;

import dev.hidly.javadda.ai.data.entity.AiCallContent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface AiCallContentRepository extends JpaRepository<AiCallContent, Long> {
    @Modifying
    @Query("delete from AiCallContent c where c.createdAt < :before")
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
