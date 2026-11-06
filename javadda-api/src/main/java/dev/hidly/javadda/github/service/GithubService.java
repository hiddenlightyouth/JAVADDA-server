package dev.hidly.javadda.github.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.github.data.dto.GithubConnectRequestDto;
import dev.hidly.javadda.github.data.dto.GithubConnectionResponseDto;
import dev.hidly.javadda.github.data.dto.GithubRepoResponseDto;
import dev.hidly.javadda.github.data.entity.GithubConnection;
import dev.hidly.javadda.github.data.exception.GithubConnectFailedException;
import dev.hidly.javadda.github.data.exception.GithubNotConnectedException;
import dev.hidly.javadda.github.data.repository.GithubConnectionRepository;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * 계정에 GitHub 계정을 연결하고, 연결한 토큰으로 레포를 읽어요. repo 권한으로 연결해서 비공개 레포도 읽어요.
 * GitHub를 부르는 동안에는 트랜잭션을 잡지 않아요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GithubService {
    private static final int REPO_PAGES = 3;

    private final GithubConnectionRepository githubConnectionRepository;
    private final GithubClient githubClient;
    private final GithubTokenCipher githubTokenCipher;
    private final AuthService authService;
    private final TransactionTemplate transactionTemplate;

    /** 연결한 계정의 아이디와 토큰이에요. 이력서 만들기가 써요. */
    public record Session(String login, String token) {
    }

    public GlobalResponse<GithubConnectionResponseDto> getConnection(String email) {
        User user = authService.getUserEntity(email);
        return GlobalResponse.ok(githubConnectionRepository.findByUser(user)
                .map(GithubConnectionResponseDto::from)
                .orElseGet(GithubConnectionResponseDto::none));
    }

    /** 화면이 받아 온 인가 코드로 연결해요. 이미 연결했으면 새 계정과 토큰으로 바꿔요. */
    public GlobalResponse<GithubConnectionResponseDto> connect(String email, GithubConnectRequestDto request) {
        User user = authService.getUserEntity(email);
        GithubClient.Token token = githubClient.exchange(request.getCode().strip(), request.getRedirectUri().strip());
        JsonNode profile = githubClient.json(token.accessToken(), "/user").orElseThrow(GithubConnectFailedException::new);

        GithubConnection saved = transactionTemplate.execute(status -> {
            GithubConnection connection = githubConnectionRepository.findByUser(user).orElseGet(() -> GithubConnection.builder().user(user).build());
            connection.setGithubId(profile.path("id").asLong());
            connection.setLogin(profile.path("login").asString(""));
            connection.setName(blankToNull(profile.path("name").asString("")));
            connection.setAvatarUrl(blankToNull(profile.path("avatar_url").asString("")));
            connection.setScopes(token.scopes());
            connection.setAccessToken(githubTokenCipher.encrypt(token.accessToken()));
            connection.setConnectedAt(LocalDateTime.now());
            return githubConnectionRepository.save(connection);
        });
        log.info("[connect] GitHub 연결: {} ({}, {})", email, saved.getLogin(), saved.getScopes());

        return GlobalResponse.ok(GithubConnectionResponseDto.from(saved));
    }

    /** 연결을 끊고 GitHub에 준 권한도 거둬요. */
    public GlobalResponse<Void> disconnect(String email) {
        User user = authService.getUserEntity(email);
        githubConnectionRepository.findByUser(user).ifPresent(connection -> {
            String token = githubTokenCipher.decrypt(connection.getAccessToken());
            forget(user);
            githubClient.revoke(token);
        });

        return GlobalResponse.ok();
    }

    /** 연결한 계정이 볼 수 있는 레포예요(내 것, 협업자로 들어간 것, 조직의 것). 최근에 푸시한 것부터예요. */
    public GlobalResponse<List<GithubRepoResponseDto>> listRepos(String email) {
        User user = authService.getUserEntity(email);
        List<GithubRepoResponseDto> repos = withSession(user, session -> {
            List<GithubRepoResponseDto> list = new ArrayList<>();
            for (int page = 1; page <= REPO_PAGES; page++) {
                JsonNode items = githubClient.json(session.token(),
                        "/user/repos?per_page=100&sort=pushed&affiliation=owner,collaborator,organization_member&page=" + page).orElse(null);
                if (items == null || !items.isArray() || items.isEmpty()) {
                    break;
                }
                items.forEach(item -> list.add(toRepo(item)));
                if (items.size() < 100) {
                    break;
                }
            }
            return list;
        });

        return GlobalResponse.ok(repos.stream()
                .sorted(Comparator.comparing(GithubRepoResponseDto::getPushedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList());
    }

    /**
     * 연결한 토큰으로 일을 해요. 연결하지 않았거나 토큰이 막혔으면(GitHub에서 권한을 거뒀으면) 연결을 지우고 C4047이에요.
     */
    public <T> T withSession(User user, Function<Session, T> work) {
        GithubConnection connection = githubConnectionRepository.findByUser(user).orElseThrow(GithubNotConnectedException::new);
        String token = githubTokenCipher.decrypt(connection.getAccessToken());
        if (token == null) {
            forget(user);
            throw new GithubNotConnectedException();
        }
        try {
            return work.apply(new Session(connection.getLogin(), token));
        } catch (GithubNotConnectedException e) {
            log.info("[withSession] GitHub 토큰이 막혀 연결을 지움: {}", connection.getLogin());
            forget(user);
            throw e;
        }
    }

    private void forget(User user) {
        transactionTemplate.executeWithoutResult(status -> githubConnectionRepository.deleteByUser(user));
    }

    private static GithubRepoResponseDto toRepo(JsonNode item) {
        return GithubRepoResponseDto.builder()
                .fullName(item.path("full_name").asString(""))
                .name(item.path("name").asString(""))
                .owner(item.path("owner").path("login").asString(""))
                .description(blankToNull(item.path("description").asString("")))
                .language(blankToNull(item.path("language").asString("")))
                .privateRepo(item.path("private").asBoolean(false))
                .fork(item.path("fork").asBoolean(false))
                .archived(item.path("archived").asBoolean(false))
                .stars(item.path("stargazers_count").asInt(0))
                .pushedAt(blankToNull(item.path("pushed_at").asString("")))
                .url(item.path("html_url").asString(""))
                .build();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
