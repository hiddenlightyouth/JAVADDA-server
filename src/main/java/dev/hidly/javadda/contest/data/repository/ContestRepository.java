package dev.hidly.javadda.contest.data.repository;

import dev.hidly.javadda.contest.data.entity.Contest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ContestRepository extends JpaRepository<Contest, String> {
    /** 마감을 모르는 공모전은 이만큼 어디에도 보이지 않으면 끝난 것으로 보고 열린 목록에서 빼요. 지우지는 않아요. */
    int KEEP_UNSEEN_DAYS = 30;

    /** 아직 마감하지 않았거나, 마감을 모르는데 최근까지 어느 사이트에 보인 공모전 */
    @Query("select c from Contest c where c.deadline >= :today or (c.deadline is null and c.lastSeenAt >= :seenAfter)")
    List<Contest> findOpen(LocalDate today, LocalDateTime seenAfter);

    default List<Contest> findOpen(LocalDate today) {
        return findOpen(today, today.atStartOfDay().minusDays(KEEP_UNSEEN_DAYS));
    }
}
