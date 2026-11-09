package dev.hidly.javadda.seen.data.entity;

import dev.hidly.javadda.user.data.entity.User;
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
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 원문을 한 번 열어 본 것이에요(목록의 읽음 표시). 키는 화면이 정해요.
 * 공고는 `posting:아이디`, 기술 블로그 글과 공모전처럼 주소로 여는 것은 `page:주소`예요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "read_mark",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "item_key"}),
        indexes = @Index(name = "idx_read_mark_user", columnList = "user_id, read_at")
)
public class ReadMark {
    /** 키의 최대 길이예요. 사용자와 함께 고유 색인을 만들어서 utf8mb4 색인 한도(3072바이트) 안에 들게 했어요. */
    public static final int KEY_LENGTH = 700;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    private User user;

    @Column(name = "item_key", nullable = false, length = KEY_LENGTH)
    private String itemKey;

    @Column(name = "read_at", nullable = false)
    private LocalDateTime readAt;
}
