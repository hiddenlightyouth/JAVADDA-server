package dev.hidly.javadda.interview.data.repository;

import dev.hidly.javadda.interview.data.entity.InterviewQuestionSet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InterviewQuestionSetRepository extends JpaRepository<InterviewQuestionSet, Long> {
    Optional<InterviewQuestionSet> findByReportId(Long reportId);
}
