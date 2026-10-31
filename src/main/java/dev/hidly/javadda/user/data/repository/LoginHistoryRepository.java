package dev.hidly.javadda.user.data.repository;

import dev.hidly.javadda.user.data.entity.LoginHistory;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {
    /** 계정의 로그인 기록을 최근 것부터 한 쪽씩 읽어요. 전체 수를 세지 않아서 다음 쪽이 있는지만 알아요. */
    Slice<LoginHistory> findAllByUserOrderByLoggedInAtDescIdDesc(User user, Pageable pageable);
}
