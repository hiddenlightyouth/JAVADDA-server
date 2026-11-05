package dev.hidly.javadda.ai.data.entity;

import dev.hidly.javadda.ai.data.enums.AiProvider;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** AI 호출 한 번의 기록이에요. 비용과 실패를 보려고 남겨요. 보낸 입력과 받은 답은 보관 기간이 있는 AiCallContent에 따로 남겨요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "ai_call")
public class AiCall {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiProvider provider;

    @Column(nullable = false, length = 100)
    private String model;

    /** 어디에 썼는지(resume, report, review, questions, answer, posting, blog-post, blog-digest, blog-outlook) */
    @Column(nullable = false, length = 50)
    private String purpose;

    private int inputTokens;

    private int outputTokens;

    private long latencyMs;

    private boolean success;

    @Column(length = 500)
    private String error;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
