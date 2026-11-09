package dev.hidly.javadda.seen.data.repository;

import dev.hidly.javadda.seen.data.entity.ReadMark;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface ReadMarkRepository extends JpaRepository<ReadMark, Long> {
    @Query("select r.itemKey from ReadMark r where r.user = :user order by r.readAt desc")
    List<String> findRecentKeys(User user, Pageable pageable);

    /** 이미 적은 키는 그대로 둬요. 같은 키를 동시에 보내도 오류 없이 한 줄만 남아요. */
    @Modifying
    @Query(value = "INSERT IGNORE INTO read_mark (user_id, item_key, read_at) VALUES (:userId, :itemKey, :readAt)", nativeQuery = true)
    void insertIgnore(Long userId, String itemKey, LocalDateTime readAt);
}
