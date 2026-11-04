package dev.hidly.javadda.interview.data.repository;

import dev.hidly.javadda.interview.data.entity.LabPracticeAnswer;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LabPracticeAnswerRepository extends JpaRepository<LabPracticeAnswer, Long> {
    /** 이 계정의 실험실 답변을 최근 것부터 읽어요. */
    List<LabPracticeAnswer> findAllByUserOrderByCreatedAtDescIdDesc(User user);
}
