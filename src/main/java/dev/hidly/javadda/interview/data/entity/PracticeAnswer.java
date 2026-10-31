package dev.hidly.javadda.interview.data.entity;

import dev.hidly.javadda.interview.data.converter.PracticeFeedbackConverter;
import dev.hidly.javadda.interview.data.dto.PracticeFeedbackResponseDto;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** 면접 연습 답변과 받은 피드백이에요. 리포트를 지우면 같이 지워져요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "practice_answer")
public class PracticeAnswer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @ToString.Exclude
    private AnalysisReport report;

    @Column(nullable = false, length = 50)
    private String questionId;

    /** 답할 때의 질문 글이에요. 예상 질문을 새로 뽑아 예전 질문이 지워져도 무엇에 답했는지 남아요. 이 칸이 생기기 전의 답변은 비어 있어요. */
    @Column(columnDefinition = "TEXT")
    private String question;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String answer;

    @Convert(converter = PracticeFeedbackConverter.class)
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private PracticeFeedbackResponseDto feedback;

    @Column(length = 100)
    private String aiModel;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
