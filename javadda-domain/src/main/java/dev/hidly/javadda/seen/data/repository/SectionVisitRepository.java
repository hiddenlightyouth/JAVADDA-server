package dev.hidly.javadda.seen.data.repository;

import dev.hidly.javadda.seen.data.entity.SectionVisit;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 화면을 연 때는 한 문장으로 넣거나 고쳐요. 읽고 고치면, 같은 화면을 동시에 열 때 MariaDB가 바뀐 줄이라며 막아요.
 */
public interface SectionVisitRepository extends JpaRepository<SectionVisit, Long> {
    List<SectionVisit> findAllByUser(User user);

    /** 그 화면을 연 때를 이 시각으로 적어요. */
    @Modifying
    @Query(value = "INSERT INTO section_visit (user_id, section, visited_at) VALUES (:userId, :section, :visitedAt) "
            + "ON DUPLICATE KEY UPDATE visited_at = VALUES(visited_at)", nativeQuery = true)
    void upsert(Long userId, String section, LocalDateTime visitedAt);

    /** 아직 적지 않은 화면만 이 시각으로 적어요. */
    @Modifying
    @Query(value = "INSERT IGNORE INTO section_visit (user_id, section, visited_at) VALUES (:userId, :section, :visitedAt)", nativeQuery = true)
    void insertIgnore(Long userId, String section, LocalDateTime visitedAt);
}
