package dev.hidly.javadda.apikey.data.entity;

import dev.hidly.javadda.apikey.data.enums.ApiKeyStatus;
import dev.hidly.javadda.common.jpa.StringListConverter;
import dev.hidly.javadda.user.data.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 외부 API 키예요. 요청할 때는 키를 만들지 않고, 승인된 뒤 사용자가 발급(재발급)할 때 원문을 한 번만 보여줘요.
 * DB에는 SHA-256 값과 앞부분(prefix)만 남기고, 발급 전에는 둘 다 null이에요.
 * 요청한 권한(requestedScopes)과 관리자가 준 권한(scopes)을 따로 둬서, 관리자가 일부만 줄 수 있어요.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "api_key", indexes = @Index(name = "idx_api_key_status", columnList = "status"))
public class ApiKey {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(nullable = false, length = 100)
    private String name;

    /** 어디에 쓰려는지(사용자가 적은 사유) */
    @Column(nullable = false, length = 2000)
    private String purpose;

    /** 쓰려는 서비스 주소. 없어도 돼요. */
    @Column(length = 500)
    private String site;

    @Column(unique = true, length = 64)
    private String keyHash;

    /** 화면에 보여줄 키 앞부분(jvd_ab12cd34) */
    @Column(length = 20)
    private String keyPrefix;

    /** 마지막으로 발급(재발급)한 때. 발급 전에는 null이에요. */
    private LocalDateTime issuedAt;

    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, length = 1000)
    @Builder.Default
    private List<String> requestedScopes = new ArrayList<>();

    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, length = 1000)
    @Builder.Default
    private List<String> scopes = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApiKeyStatus status;

    /** 1분에 부를 수 있는 수 */
    private int perMinute;

    /** 하루(한국 시각)에 부를 수 있는 수 */
    private int perDay;

    /** 이때가 지나면 쓸 수 없어요. 없으면 계속 써요. */
    private LocalDateTime expiresAt;

    /** 관리자가 남긴 말(거절 이유 등). 사용자에게도 보여요. */
    @Column(length = 1000)
    private String note;

    @Column(length = 255)
    private String reviewedBy;

    private LocalDateTime reviewedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastUsedAt;
}
