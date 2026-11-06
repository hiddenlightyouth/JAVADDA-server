package dev.hidly.javadda.review.data.repository;

import dev.hidly.javadda.review.data.entity.DocumentReview;
import dev.hidly.javadda.review.data.enums.DocType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DocumentReviewRepository extends JpaRepository<DocumentReview, Long> {
    Optional<DocumentReview> findByReportIdAndDocType(Long reportId, DocType docType);
}
