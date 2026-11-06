package dev.hidly.javadda.user.data.entity;

import jakarta.persistence.*;
import dev.hidly.javadda.user.data.enums.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "user")
public class User implements UserDetails {
    private static final long serialVersionUID = 6014984039564979072L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private UserRole role = UserRole.USER;

    /** 연결한 GitHub 계정의 아이디(숫자). GitHub로 로그인할 때 이 값으로 찾아요. */
    @Column(unique = true)
    private Long githubId;

    /** 연결한 GitHub 아이디(로그인 이름). 화면에 보여줘요. */
    @Column(length = 100)
    private String githubLogin;

    /** GitHub로만 가입해서 비밀번호로 로그인할 수 없는 계정이에요. 이 계정은 GitHub 연결을 끊을 수 없어요. */
    @Column(nullable = false)
    @Builder.Default
    private boolean socialOnly = false;

    /** 관리자가 비밀번호를 초기화해서, 다음 로그인 때 새 비밀번호로 바꿔야 하는 계정이에요. */
    @Column(nullable = false)
    @Builder.Default
    private boolean passwordChangeRequired = false;

    /** 관리자가 이용을 정지한 때예요. null이면 정지되지 않은 계정이에요. 정지된 계정은 로그인과 토큰 재발급이 막혀요. */
    @Column
    private LocalDateTime suspendedAt;

    /** 관리자가 적은 정지 사유예요. 로그인을 막을 때 함께 보여주지는 않아요. */
    @Column(length = 200)
    private String suspendReason;

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime registeredAt;

    @UpdateTimestamp
    @Column
    private LocalDateTime modifiedAt;

    public boolean isSuspended() {
        return suspendedAt != null;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(this.role.getValue()));
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !isSuspended();
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
