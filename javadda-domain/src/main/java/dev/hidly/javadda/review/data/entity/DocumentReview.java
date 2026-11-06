package dev.hidly.javadda.review.data.entity;

import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.review.data.converter.DocumentReviewConverter;
import dev.hidly.javadda.review.data.model.DocumentReviewResponseDto;
import dev.hidly.javadda.review.data.enums.DocType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** AI가 쓴 서류 검증이에요. 리포트와 문서 종류마다 한 번만 만들고 다시 쓰고, 리포트를 지우면 같이 지워져요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "document_review", uniqueConstraints = @UniqueConstraint(columnNames = {"report_id", "doc_type"}))
public class DocumentReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @ToString.Exclude
    private AnalysisReport report;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 20)
    private DocType docType;

    @Convert(converter = DocumentReviewConverter.class)
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private DocumentReviewResponseDto content;

    @Column(length = 100)
    private String aiModel;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
