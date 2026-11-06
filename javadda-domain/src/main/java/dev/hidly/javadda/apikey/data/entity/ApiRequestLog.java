package dev.hidly.javadda.apikey.data.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 외부 API 호출 한 번이에요. 호출량과 실패를 보려고 남기고, 응답 내용은 남기지 않아요. */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "api_request_log", indexes = {
        @Index(name = "idx_api_request_log_key_created", columnList = "apiKeyId, createdAt"),
        @Index(name = "idx_api_request_log_created", columnList = "createdAt")
})
public class ApiRequestLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long apiKeyId;

    /** 부른 API의 권한. 키가 막혀 권한을 모르면 null이에요. */
    @Column(length = 40)
    private String scope;

    @Column(nullable = false, length = 10)
    private String method;

    /** 주소의 모양(/api/public/v1/postings/{id}) */
    @Column(nullable = false, length = 200)
    private String path;

    private int status;

    private long latencyMs;

    @Column(length = 64)
    private String ipAddress;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
