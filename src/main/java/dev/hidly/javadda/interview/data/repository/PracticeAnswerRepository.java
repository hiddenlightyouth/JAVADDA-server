package dev.hidly.javadda.interview.data.repository;

import dev.hidly.javadda.interview.data.entity.PracticeAnswer;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PracticeAnswerRepository extends JpaRepository<PracticeAnswer, Long> {
    /** 리포트의 연습 답변을 최근 것부터 읽어요. */
    List<PracticeAnswer> findAllByReportOrderByCreatedAtDescIdDesc(AnalysisReport report);
}
