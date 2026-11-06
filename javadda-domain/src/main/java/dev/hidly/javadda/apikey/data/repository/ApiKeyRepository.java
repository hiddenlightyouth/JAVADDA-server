package dev.hidly.javadda.apikey.data.repository;

import dev.hidly.javadda.apikey.data.entity.ApiKey;
import dev.hidly.javadda.apikey.data.enums.ApiKeyStatus;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {
    Optional<ApiKey> findByKeyHash(String keyHash);

    List<ApiKey> findAllByUserOrderByCreatedAtDesc(User user);

    long countByUserAndStatusIn(User user, Collection<ApiKeyStatus> statuses);

    long countByStatus(ApiKeyStatus status);

    /** 마지막으로 쓴 때를 1분에 한 번만 고쳐요. */
    @Modifying
    @Query("update ApiKey k set k.lastUsedAt = :now where k.id = :id and (k.lastUsedAt is null or k.lastUsedAt < :before)")
    int touch(@Param("id") Long id, @Param("now") LocalDateTime now, @Param("before") LocalDateTime before);
}
