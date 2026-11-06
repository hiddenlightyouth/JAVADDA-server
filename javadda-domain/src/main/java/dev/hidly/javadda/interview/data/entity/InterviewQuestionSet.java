package dev.hidly.javadda.interview.data.entity;

import dev.hidly.javadda.interview.data.converter.InterviewQuestionListConverter;
import dev.hidly.javadda.interview.data.model.InterviewQuestionResponseDto;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 리포트의 예상 질문이에요. AI가 쓴 질문은 매번 달라서, 한 번 만들면 저장해 두고 연습 답변이 아이디로 찾아요.
 * 리포트를 지우면 같이 지워져요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "interview_question_set")
public class InterviewQuestionSet {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @ToString.Exclude
    private AnalysisReport report;

    @Convert(converter = InterviewQuestionListConverter.class)
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<InterviewQuestionResponseDto> questions = new ArrayList<>();

    /** 질문을 쓴 AI 모델. 규칙으로 만들었으면 비어 있어요. */
    @Column(length = 100)
    private String aiModel;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
