package dev.hidly.javadda.github.data.entity;

import dev.hidly.javadda.user.data.entity.User;
import jakarta.persistence.Column;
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

import java.time.LocalDateTime;

/**
 * 계정에 연결한 GitHub 계정이에요. 계정마다 하나예요.
 * 토큰은 비공개 레포까지 읽는 값이라 암호화해서 저장하고(GithubTokenCipher), 응답에는 내보내지 않아요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "github_connection")
public class GithubConnection {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @ToString.Exclude
    private User user;

    /** GitHub 계정의 숫자 아이디 */
    @Column(nullable = false)
    private Long githubId;

    @Column(nullable = false, length = 100)
    private String login;

    @Column(length = 255)
    private String name;

    @Column(length = 500)
    private String avatarUrl;

    /** 받은 권한(쉼표로 이어요). repo가 있으면 비공개 레포도 읽어요. */
    @Column(length = 255)
    private String scopes;

    /** 암호화한 액세스 토큰(Base64) */
    @Column(nullable = false, length = 1000)
    @ToString.Exclude
    private String accessToken;

    @Column(nullable = false)
    private LocalDateTime connectedAt;
}
