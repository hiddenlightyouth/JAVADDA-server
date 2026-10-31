package dev.hidly.javadda.user.data.entity;

import jakarta.persistence.Column;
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

/** 로그인 기록 한 줄이에요. 로그인(가입 포함)할 때마다 기기, 주소, 때를 남겨요. 계정을 지우면 같이 지워져요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "login_history", indexes = @Index(name = "idx_login_history_user", columnList = "user_id, logged_in_at"))
public class LoginHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @ToString.Exclude
    private User user;

    /** 이 로그인으로 만든 세션의 아이디예요. 지금 쓰는 기기의 기록인지 알아볼 때 써요. */
    @Column(nullable = false, length = 64)
    private String sessionId;

    @Column(length = 100)
    private String deviceName;

    @Column(length = 500)
    private String userAgent;

    @Column(length = 64)
    private String ipAddress;

    @Column(nullable = false)
    private LocalDateTime loggedInAt;
}
