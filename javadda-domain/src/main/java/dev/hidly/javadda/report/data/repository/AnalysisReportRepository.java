package dev.hidly.javadda.report.data.repository;

import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.data.enums.ReportStatus;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnalysisReportRepository extends JpaRepository<AnalysisReport, Long> {
    @EntityGraph(attributePaths = {"posting", "posting.company"})
    List<AnalysisReport> findAllByUserOrderByCreatedAtDescIdDesc(User user);

    @EntityGraph(attributePaths = {"posting", "posting.company"})
    Optional<AnalysisReport> findByIdAndUser(Long id, User user);

    @EntityGraph(attributePaths = {"posting", "posting.company", "user"})
    Optional<AnalysisReport> findWithDetailsById(Long id);

    Optional<AnalysisReport> findFirstByUserAndPostingAndResumeIdAndStatusNot(User user, JobPosting posting, Long resumeId,
                                                                              ReportStatus status);

    List<AnalysisReport> findAllByUserAndPostingAndResumeId(User user, JobPosting posting, Long resumeId);
}
