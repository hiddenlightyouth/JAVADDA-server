package dev.hidly.javadda.github.data.dto;

import dev.hidly.javadda.github.data.entity.GithubConnection;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 연결한 GitHub 계정이에요. 연결하지 않았으면 connected만 false예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GithubConnectionResponseDto {
    private boolean connected;
    private String login;
    private String name;
    private String avatarUrl;
    /** 비공개 레포까지 읽을 수 있는지(repo 권한) */
    private boolean privateAccess;
    private LocalDateTime connectedAt;

    public static GithubConnectionResponseDto none() {
        return GithubConnectionResponseDto.builder().connected(false).build();
    }

    public static GithubConnectionResponseDto from(GithubConnection connection) {
        return GithubConnectionResponseDto.builder()
                .connected(true)
                .login(connection.getLogin())
                .name(connection.getName())
                .avatarUrl(connection.getAvatarUrl())
                .privateAccess(hasRepoScope(connection.getScopes()))
                .connectedAt(connection.getConnectedAt())
                .build();
    }

    private static boolean hasRepoScope(String scopes) {
        if (scopes == null) {
            return false;
        }
        for (String scope : scopes.split(",")) {
            if (scope.strip().equals("repo")) {
                return true;
            }
        }
        return false;
    }
}
