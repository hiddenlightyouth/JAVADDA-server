package dev.hidly.javadda.apikey.data.repository;

import dev.hidly.javadda.apikey.data.entity.ApiRequestLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ApiRequestLogRepository extends JpaRepository<ApiRequestLog, Long> {
    List<ApiRequestLog> findAllByApiKeyIdOrderByCreatedAtDescIdDesc(Long apiKeyId, Pageable pageable);

    List<ApiRequestLog> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    @Query("select count(l) from ApiRequestLog l where l.apiKeyId = :id and l.createdAt >= :from")
    long countSince(@Param("id") Long id, @Param("from") LocalDateTime from);

    @Modifying
    @Query("delete from ApiRequestLog l where l.createdAt < :before")
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
