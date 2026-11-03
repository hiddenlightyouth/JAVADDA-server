package dev.hidly.javadda.contest.data.repository;

import dev.hidly.javadda.contest.data.entity.Contest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ContestRepository extends JpaRepository<Contest, String> {
    /** 아직 마감하지 않았거나 마감을 모르는 공모전 */
    @Query("select c from Contest c where c.deadline is null or c.deadline >= :today")
    List<Contest> findOpen(LocalDate today);

    /** 마감이 지난 지 오래되었거나, 마감을 모르는데 한동안 어느 사이트에도 보이지 않은 공모전을 지워요. */
    @Modifying
    @Query("delete from Contest c where c.deadline < :closedBefore or (c.deadline is null and c.lastSeenAt < :unseenBefore)")
    int deleteStale(LocalDate closedBefore, LocalDateTime unseenBefore);
}
