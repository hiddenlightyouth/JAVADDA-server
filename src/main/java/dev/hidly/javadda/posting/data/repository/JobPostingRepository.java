package dev.hidly.javadda.posting.data.repository;

import dev.hidly.javadda.posting.data.entity.JobPosting;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface JobPostingRepository extends JpaRepository<JobPosting, String> {
    /** 열려 있는 공고만이에요. */
    @EntityGraph(attributePaths = "company")
    @Query("select p from JobPosting p where p.closedAt is null")
    List<JobPosting> findOpenWithCompany();

    @Query("select p from JobPosting p where p.company.id = :companyId")
    List<JobPosting> findAllByCompanyId(String companyId);

    @EntityGraph(attributePaths = "company")
    @Query("select p from JobPosting p where p.id = :id")
    Optional<JobPosting> findWithCompanyById(String id);
}
