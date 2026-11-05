package dev.hidly.javadda.ai.data.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * AI 호출 한 번에 보낸 입력과 받은 답이에요. 관리자 화면에서 무엇을 주고받았는지 보려고 남겨요.
 * 서류 원문이 들어 있어서 `ai.log-retention-days`가 지나면 지워요(AiCallContentCleaner). 시스템 프롬프트는 파일이라 남기지 않아요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "ai_call_content", indexes = @Index(name = "idx_ai_call_content_created_at", columnList = "createdAt"))
public class AiCallContent {
    /** AiCall의 아이디와 같아요. */
    @Id
    private Long callId;

    @Column(columnDefinition = "LONGTEXT")
    private String input;

    /** 받은 답 그대로예요. 읽지 못한 답도 남겨요. 호출 자체가 실패했으면 null이에요. */
    @Column(columnDefinition = "LONGTEXT")
    private String output;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
