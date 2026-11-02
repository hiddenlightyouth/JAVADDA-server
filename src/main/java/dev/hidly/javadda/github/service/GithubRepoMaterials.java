package dev.hidly.javadda.github.service;

import dev.hidly.javadda.common.redis.RedisService;
import dev.hidly.javadda.github.data.exception.GithubNotConnectedException;
import dev.hidly.javadda.github.data.exception.GithubRepoNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * 레포 하나로 이력서의 프로젝트 경험을 쓸 재료를 모아요. 예전 Lofy(WhoIsLoafing)의 포트폴리오 재료와 같은 모양이에요.
 * 레포 정보, 언어 비율, 폴더 모양, README, 의존성 파일, 참여자 수, 내 커밋과 PR 제목, 팀 전체의 최근 커밋이에요.
 * 연결한 계정의 토큰으로 읽어서 비공개 레포도 돼요. 요청은 가상 스레드로 한꺼번에 보내요.
 * 모은 재료는 계정과 레포마다 Redis에 6시간 둬서, 경험을 고칠 때마다 GitHub를 다시 부르지 않아요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GithubRepoMaterials {
    private static final ExecutorService PARALLEL = Executors.newVirtualThreadPerTaskExecutor();
    private static final Pattern REPO_NAME = Pattern.compile("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})/[A-Za-z0-9._-]{1,100}$");
    private static final Set<String> MANIFESTS = Set.of(
            "package.json", "build.gradle", "build.gradle.kts", "settings.gradle", "pom.xml", "requirements.txt", "pyproject.toml",
            "go.mod", "cargo.toml", "gemfile", "composer.json", "pubspec.yaml", "podfile", "package.swift", "docker-compose.yml",
            "docker-compose.yaml", "dockerfile");
    private static final int README_LIMIT = 6000;
    private static final int MANIFEST_LIMIT = 3000;
    private static final int MANIFEST_MAX_DEPTH = 3;
    private static final int MAX_MANIFESTS = 5;
    private static final int MAX_TREE_LINES = 120;
    private static final int MAX_LANGUAGES = 8;
    private static final int MAX_MY_COMMITS = 80;
    private static final int MAX_MY_PULLS = 40;
    private static final int MAX_TEAM_COMMITS = 40;
    private static final String CACHE_PREFIX = "github:material:v1:";
    private static final Duration CACHE_TTL = Duration.ofHours(6);

    private final GithubClient githubClient;
    private final RedisService redisService;
    private final ObjectMapper objectMapper;

    /** AI에 넘길 글(text)과, 서버가 직접 정하는 값(공개 여부, 기간, 참여자 수)이에요. */
    public record Material(String repo, String name, String url, boolean privateRepo, String description, String createdAt,
                           String pushedAt, int members, List<String> languages, String text) {
    }

    public static boolean isRepoName(String fullName) {
        return fullName != null && REPO_NAME.matcher(fullName).matches();
    }

    /** 6시간 안에 모은 재료가 있으면 그것을, 없으면 새로 모아요. */
    public Material cached(GithubService.Session session, String fullName) {
        String key = cacheKey(session, fullName);
        try {
            Object stored = redisService.getValues(key);
            if (stored instanceof String json) {
                return objectMapper.readValue(json, Material.class);
            }
        } catch (RuntimeException e) {
            log.warn("[cached] 저장해 둔 재료를 읽지 못함: {} {}", fullName, e.getMessage());
        }
        return collect(session, fullName);
    }

    private static String cacheKey(GithubService.Session session, String fullName) {
        return CACHE_PREFIX + session.login().toLowerCase(Locale.ROOT) + ":" + fullName.toLowerCase(Locale.ROOT);
    }

    public Material collect(GithubService.Session session, String fullName) {
        if (!isRepoName(fullName)) {
            throw new GithubRepoNotFoundException();
        }
        String token = session.token();
        String base = "/repos/" + fullName;
        JsonNode repo = githubClient.json(token, base).orElseThrow(GithubRepoNotFoundException::new);
        String branch = repo.path("default_branch").asString("main");
        String login = session.login();

        CompletableFuture<JsonNode> languagesFuture = async(() -> githubClient.json(token, base + "/languages").orElse(null));
        CompletableFuture<String> readmeFuture = async(() -> githubClient.raw(token, base + "/readme").orElse(""));
        CompletableFuture<JsonNode> contributorsFuture = async(() -> githubClient.json(token, base + "/contributors?per_page=100").orElse(null));
        CompletableFuture<JsonNode> myCommitsFuture = async(() ->
                githubClient.json(token, base + "/commits?per_page=100&author=" + URLEncoder.encode(login, StandardCharsets.UTF_8)).orElse(null));
        CompletableFuture<JsonNode> teamCommitsFuture = async(() -> githubClient.json(token, base + "/commits?per_page=" + MAX_TEAM_COMMITS).orElse(null));
        CompletableFuture<JsonNode> pullsFuture = async(() -> githubClient.json(token, base + "/pulls?state=all&per_page=100").orElse(null));
        JsonNode tree = githubClient.json(token, base + "/git/trees/" + URLEncoder.encode(branch, StandardCharsets.UTF_8) + "?recursive=1").orElse(null);

        List<String> files = new ArrayList<>();
        if (tree != null) {
            tree.path("tree").forEach(item -> {
                if ("blob".equals(item.path("type").asString(""))) {
                    files.add(item.path("path").asString(""));
                }
            });
        }
        String manifests = readManifests(token, base, files);

        Map<String, Long> languageBytes = new LinkedHashMap<>();
        JsonNode languages = await(languagesFuture);
        if (languages != null) {
            languages.propertyNames().forEach(name -> languageBytes.put(name, languages.path(name).asLong(0)));
        }
        long totalBytes = Math.max(1, languageBytes.values().stream().mapToLong(Long::longValue).sum());
        List<String> languageNames = languageBytes.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(MAX_LANGUAGES)
                .map(Map.Entry::getKey)
                .toList();

        List<String> people = new ArrayList<>();
        int myContributions = 0;
        JsonNode contributors = await(contributorsFuture);
        if (contributors != null && contributors.isArray()) {
            for (JsonNode person : contributors) {
                String personLogin = person.path("login").asString("");
                if (isBot(personLogin)) {
                    continue;
                }
                people.add(personLogin + " 커밋 " + person.path("contributions").asInt(0) + "개");
                if (personLogin.equalsIgnoreCase(login)) {
                    myContributions = person.path("contributions").asInt(0);
                }
            }
        }
        List<String> myCommits = commitLines(await(myCommitsFuture), MAX_MY_COMMITS);
        List<String> teamCommits = commitLines(await(teamCommitsFuture), MAX_TEAM_COMMITS);
        List<String> myPulls = new ArrayList<>();
        List<String> teamPulls = new ArrayList<>();
        JsonNode pulls = await(pullsFuture);
        if (pulls != null && pulls.isArray()) {
            for (JsonNode pull : pulls) {
                String author = pull.path("user").path("login").asString("");
                if (isBot(author)) {
                    continue;
                }
                String title = pull.path("title").asString("").strip();
                if (author.equalsIgnoreCase(login) && myPulls.size() < MAX_MY_PULLS) {
                    myPulls.add(title);
                } else if (teamPulls.size() < 30) {
                    teamPulls.add(title + " (@" + author + ")");
                }
            }
        }

        StringBuilder text = new StringBuilder();
        text.append("<repo>\n")
                .append("이름: ").append(repo.path("full_name").asString(fullName)).append('\n')
                .append("설명: ").append(orNone(repo.path("description").asString(""))).append('\n')
                .append("주제: ").append(orNone(String.join(", ", topics(repo)))).append('\n')
                .append("만든 날: ").append(orNone(repo.path("created_at").asString(""))).append('\n')
                .append("마지막 푸시: ").append(orNone(repo.path("pushed_at").asString(""))).append('\n')
                .append("참여자 수: ").append(Math.max(1, people.size())).append('\n')
                .append("</repo>\n\n");
        text.append("<languages note=\"코드에서 차지하는 비율\">")
                .append(orNone(String.join(", ", languageNames.stream()
                        .map(name -> name + " " + Math.round(languageBytes.get(name) * 100.0 / totalBytes) + "%")
                        .toList())))
                .append("</languages>\n\n");
        text.append("<tree>\n").append(String.join("\n", shallowTree(files))).append("\n</tree>\n\n");
        text.append("<readme>\n").append(orNone(truncate(await(readmeFuture), README_LIMIT))).append("\n</readme>\n\n");
        text.append("<manifests>\n").append(orNone(manifests)).append("\n</manifests>\n\n");
        text.append("<team note=\"봇은 뺐어요\">\n").append(orNone(String.join("\n", people.stream().limit(15).map(line -> "- " + line).toList()))).append("\n</team>\n\n");
        text.append("<me>@").append(login).append(myContributions > 0 ? " (커밋 " + myContributions + "개)" : "").append("</me>\n\n");
        text.append("<my_commits>\n").append(orNone(bullets(myCommits))).append("\n</my_commits>\n\n");
        text.append("<my_pulls>\n").append(orNone(bullets(myPulls))).append("\n</my_pulls>\n\n");
        text.append("<recent_pulls note=\"팀 전체\">\n").append(orNone(bullets(teamPulls))).append("\n</recent_pulls>\n\n");
        text.append("<recent_commits note=\"팀 전체\">\n").append(orNone(bullets(teamCommits))).append("\n</recent_commits>");

        Material material = new Material(
                repo.path("full_name").asString(fullName),
                repo.path("name").asString(fullName.substring(fullName.indexOf('/') + 1)),
                repo.path("html_url").asString("https://github.com/" + fullName),
                repo.path("private").asBoolean(false),
                repo.path("description").asString(""),
                repo.path("created_at").asString(""),
                repo.path("pushed_at").asString(""),
                Math.max(1, people.size()),
                languageNames,
                text.toString());
        try {
            redisService.setValues(cacheKey(session, fullName), objectMapper.writeValueAsString(material), CACHE_TTL);
        } catch (RuntimeException e) {
            log.warn("[collect] 재료를 저장하지 못함: {} {}", fullName, e.getMessage());
        }
        return material;
    }

    private String readManifests(String token, String base, List<String> files) {
        StringBuilder manifests = new StringBuilder();
        int count = 0;
        for (String path : files) {
            String fileName = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            if (!MANIFESTS.contains(fileName) || path.chars().filter(c -> c == '/').count() >= MANIFEST_MAX_DEPTH || path.contains("node_modules/")) {
                continue;
            }
            Optional<String> content = githubClient.raw(token, base + "/contents/" + encodePath(path));
            if (content.isEmpty()) {
                continue;
            }
            manifests.append("[").append(path).append("]\n").append(truncate(content.get(), MANIFEST_LIMIT)).append("\n\n");
            if (++count >= MAX_MANIFESTS) {
                break;
            }
        }
        return manifests.toString().strip();
    }

    /** 폴더 모양을 두 단계까지만 적어요. 파일이 수천 개여도 AI에 넘기는 글이 길어지지 않아요. */
    private static List<String> shallowTree(List<String> files) {
        Set<String> lines = new LinkedHashSet<>();
        for (String path : files) {
            String[] parts = path.split("/");
            lines.add(parts.length == 1 ? parts[0] : parts[0] + "/");
            if (parts.length > 2) {
                lines.add("  " + parts[0] + "/" + parts[1] + "/");
            } else if (parts.length == 2) {
                lines.add("  " + path);
            }
            if (lines.size() >= MAX_TREE_LINES) {
                break;
            }
        }
        return List.copyOf(lines);
    }

    private static List<String> commitLines(JsonNode commits, int limit) {
        List<String> lines = new ArrayList<>();
        if (commits == null || !commits.isArray()) {
            return lines;
        }
        for (JsonNode commit : commits) {
            if (commit.path("parents").size() > 1 || isBot(commit.path("author").path("login").asString(""))) {
                continue;
            }
            String message = commit.path("commit").path("message").asString("").strip();
            int newline = message.indexOf('\n');
            String first = (newline < 0 ? message : message.substring(0, newline)).strip();
            if (!first.isEmpty() && !first.toLowerCase(Locale.ROOT).startsWith("merge ")) {
                lines.add(truncate(first, 200));
            }
            if (lines.size() >= limit) {
                break;
            }
        }
        return lines;
    }

    private static List<String> topics(JsonNode repo) {
        List<String> topics = new ArrayList<>();
        repo.path("topics").forEach(topic -> topics.add(topic.asString("")));
        return topics;
    }

    private static boolean isBot(String login) {
        String lower = login == null ? "" : login.toLowerCase(Locale.ROOT);
        return lower.endsWith("[bot]") || lower.endsWith("-bot") || lower.equals("dependabot") || lower.equals("github-actions");
    }

    private static String encodePath(String path) {
        return String.join("/", Arrays.stream(path.split("/"))
                .map(part -> URLEncoder.encode(part, StandardCharsets.UTF_8).replace("+", "%20"))
                .toList());
    }

    private static String bullets(List<String> lines) {
        return String.join("\n", lines.stream().map(line -> "- " + line).toList());
    }

    private static String orNone(String value) {
        return value == null || value.isBlank() ? "없음" : value;
    }

    private static String truncate(String value, int limit) {
        if (value == null) {
            return "";
        }
        return value.length() <= limit ? value : value.substring(0, limit) + "...";
    }

    private static <T> CompletableFuture<T> async(Supplier<T> work) {
        return CompletableFuture.supplyAsync(work, PARALLEL);
    }

    /** 재료 하나를 못 읽어도 나머지로 써요. 다만 토큰이 막힌 것은 그대로 알려요. */
    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof GithubNotConnectedException notConnected) {
                throw notConnected;
            }
            return null;
        }
    }
}
