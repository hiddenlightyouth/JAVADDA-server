package dev.hidly.javadda.interview.data.entity;

import dev.hidly.javadda.interview.data.converter.PracticeFeedbackConverter;
import dev.hidly.javadda.interview.data.model.PracticeFeedbackResponseDto;
import dev.hidly.javadda.user.data.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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

/**
 * 잡아따 Labs 기술 면접의 답변과 받은 피드백이에요. 리포트 없이 계정에 붙어요. 계정을 지우면 같이 지워져요.
 * 질문은 화면이 가진 목록(techQuestions.ts)이라 질문 글과 분야를 답할 때의 모습 그대로 같이 남겨요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "lab_practice_answer", indexes = @Index(name = "idx_lab_practice_answer_user", columnList = "user_id, created_at"))
public class LabPracticeAnswer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @ToString.Exclude
    private User user;

    /** 화면 목록의 질문 아이디(be-1, fe-1)예요. */
    @Column(nullable = false, length = 50)
    private String questionId;

    @Column(nullable = false, length = 300)
    private String question;

    @Column(length = 100)
    private String topic;

    /** 고른 가상 면접관(balanced, friendly, strict)이에요. */
    @Column(nullable = false, length = 20)
    private String interviewer;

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
