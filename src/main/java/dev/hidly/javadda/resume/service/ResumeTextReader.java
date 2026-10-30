package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.resume.data.enums.ResumeSource;
import dev.hidly.javadda.resume.data.exception.ExternalFetchFailedException;
import dev.hidly.javadda.resume.data.exception.ResumeFileInvalidException;
import dev.hidly.javadda.resume.data.exception.ResumeLinkInvalidException;
import dev.hidly.javadda.resume.data.exception.ResumeParseFailedException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 올린 서류에서 글자를 꺼내요. PDF는 PDFBox로 읽고, GitHub는 공개 API로 README와 레포 설명을, 노션은 공개 페이지의 글자를 읽어요.
 * 링크는 정해 둔 도메인만 받고, 우리가 만든 주소(api.github.com)나 그 도메인으로만 요청해요. 리다이렉트는 따라가지 않아요.
 */
@Slf4j
@Component
public class ResumeTextReader {
    private static final int MAX_BODY_BYTES = 2_000_000;
    private static final int MAX_REPOS = 30;
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final String GITHUB_API = "https://api.github.com";
    private static final Pattern GITHUB_PATH = Pattern.compile("^/([A-Za-z0-9](?:[A-Za-z0-9-]{0,38}))(?:/([A-Za-z0-9._-]{1,100}))?(?:/.*)?$");
    private static final Pattern SCRIPT_OR_STYLE = Pattern.compile("(?is)<(script|style|noscript)[^>]*>.*?</\\1>");
    private static final Pattern BLOCK_TAG = Pattern.compile("(?i)</?(p|div|br|li|h[1-6]|tr|section|article)[^>]*>");
    private static final Pattern TAG = Pattern.compile("<[^>]+>");

    private final ObjectMapper objectMapper;
    private final String githubToken;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public ResumeTextReader(ObjectMapper objectMapper, @Value("${github.token:}") String githubToken) {
        this.objectMapper = objectMapper;
        this.githubToken = githubToken;
    }

    public record LinkDocument(ResumeSource source, String text) {
    }

    public String readPdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResumeFileInvalidException();
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            log.warn("[readPdf] 업로드 파일을 읽지 못함: {}", e.getMessage());
            throw new ResumeParseFailedException();
        }
        if (bytes.length < 5 || !new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) {
            throw new ResumeFileInvalidException();
        }
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        } catch (IOException e) {
            log.warn("[readPdf] PDF에서 글자를 꺼내지 못함: {}", e.getMessage());
            throw new ResumeParseFailedException();
        }
    }

    public LinkDocument readLink(String link) {
        URI uri = parseLink(link);
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.equals("github.com") || host.equals("www.github.com")) {
            return new LinkDocument(ResumeSource.GITHUB, readGithub(uri.getPath()));
        }
        if (isNotionHost(host)) {
            return new LinkDocument(ResumeSource.NOTION, readNotion(uri));
        }
        throw new ResumeLinkInvalidException();
    }

    private static URI parseLink(String link) {
        String trimmed = link.strip();
        if (!trimmed.matches("(?i)^https?://.*")) {
            trimmed = "https://" + trimmed;
        }
        try {
            URI uri = new URI(trimmed);
            if (uri.getHost() == null || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) {
                throw new ResumeLinkInvalidException();
            }
            return uri;
        } catch (URISyntaxException e) {
            throw new ResumeLinkInvalidException();
        }
    }

    private static boolean isNotionHost(String host) {
        return host.equals("notion.so") || host.equals("www.notion.so") || host.endsWith(".notion.site");
    }

    // ---------- GitHub ----------

    private String readGithub(String path) {
        Matcher matcher = GITHUB_PATH.matcher(path == null || path.isEmpty() ? "/" : path);
        if (!matcher.matches()) {
            throw new ResumeLinkInvalidException();
        }
        String owner = matcher.group(1);
        String repo = matcher.group(2);
        StringBuilder text = new StringBuilder();
        if (repo != null) {
            appendRepo(text, githubJson("/repos/" + owner + "/" + repo).orElseThrow(ResumeLinkInvalidException::new));
            githubJson("/repos/" + owner + "/" + repo + "/languages").ifPresent(languages ->
                    text.append("사용 언어: ").append(String.join(", ", languages.propertyNames())).append("\n\n"));
            githubRaw("/repos/" + owner + "/" + repo + "/readme").ifPresent(readme -> text.append(cleanMarkdown(readme)));
        } else {
            JsonNode repos = githubJson("/users/" + owner + "/repos?per_page=100&sort=updated&type=owner")
                    .orElseThrow(ResumeLinkInvalidException::new);
            githubRaw("/repos/" + owner + "/" + owner + "/readme").ifPresent(readme -> text.append(cleanMarkdown(readme)).append("\n\n"));
            int count = 0;
            for (JsonNode item : repos) {
                if (item.path("fork").asBoolean(false)) {
                    continue;
                }
                appendRepo(text, item);
                if (++count >= MAX_REPOS) {
                    break;
                }
            }
        }
        return text.toString();
    }

    private static void appendRepo(StringBuilder text, JsonNode repo) {
        text.append(repo.path("name").asString(""));
        String description = repo.path("description").asString("");
        if (!description.isBlank()) {
            text.append(": ").append(description.strip());
        }
        String language = repo.path("language").asString("");
        if (!language.isBlank()) {
            text.append(". 사용 언어: ").append(language);
        }
        List<String> topics = new ArrayList<>();
        repo.path("topics").forEach(topic -> topics.add(topic.asString("")));
        if (!topics.isEmpty()) {
            text.append(". 주제: ").append(String.join(", ", topics));
        }
        text.append(".\n\n");
    }

    private Optional<JsonNode> githubJson(String path) {
        return githubGet(path, "application/vnd.github+json").map(body -> {
            try {
                return objectMapper.readTree(body);
            } catch (RuntimeException e) {
                throw new ExternalFetchFailedException();
            }
        });
    }

    private Optional<String> githubRaw(String path) {
        return githubGet(path, "application/vnd.github.raw+json");
    }

    /** 404면 빈 값이에요(없는 레포나 README). 그 밖의 실패는 외부 서비스 오류예요. */
    private Optional<String> githubGet(String path, String accept) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(GITHUB_API + path))
                .timeout(TIMEOUT)
                .header("Accept", accept)
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "JAVADDA-server");
        if (githubToken != null && !githubToken.isBlank()) {
            request.header("Authorization", "Bearer " + githubToken);
        }
        HttpResponse<InputStream> response = send(request.GET().build());
        if (response.statusCode() == 404) {
            discard(response);
            return Optional.empty();
        }
        if (response.statusCode() / 100 != 2) {
            discard(response);
            log.warn("[githubGet] GitHub 응답 실패: {} {}", response.statusCode(), path);
            throw new ExternalFetchFailedException();
        }
        return Optional.of(readBody(response));
    }

    private static String cleanMarkdown(String markdown) {
        return markdown
                .replaceAll("(?s)```.*?```", " ")
                .replaceAll("!\\[[^]]*]\\([^)]*\\)", " ")
                .replaceAll("\\[([^]]*)]\\([^)]*\\)", "$1")
                .replaceAll("<[^>]+>", " ")
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("[*_`>|]", " ");
    }

    // ---------- 노션 ----------

    private String readNotion(URI uri) {
        URI target = URI.create("https://" + uri.getHost() + (uri.getRawPath() == null ? "/" : uri.getRawPath()));
        HttpResponse<InputStream> response = send(HttpRequest.newBuilder(target)
                .timeout(TIMEOUT)
                .header("User-Agent", "Mozilla/5.0 (compatible; JAVADDA-server)")
                .GET()
                .build());
        if (response.statusCode() == 404) {
            discard(response);
            throw new ResumeLinkInvalidException();
        }
        if (response.statusCode() / 100 != 2) {
            discard(response);
            log.warn("[readNotion] 노션 응답 실패: {}", response.statusCode());
            throw new ExternalFetchFailedException();
        }
        String html = readBody(response);
        String text = TAG.matcher(BLOCK_TAG.matcher(SCRIPT_OR_STYLE.matcher(html).replaceAll(" ")).replaceAll("\n\n")).replaceAll(" ");
        return text.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'");
    }

    // ---------- 공통 ----------

    private HttpResponse<InputStream> send(HttpRequest request) {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException e) {
            log.warn("[send] 외부 요청 실패: {} {}", request.uri().getHost(), e.getMessage());
            throw new ExternalFetchFailedException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ExternalFetchFailedException();
        }
    }

    private static void discard(HttpResponse<InputStream> response) {
        try {
            response.body().close();
        } catch (IOException ignored) {
            // 닫다가 난 오류는 응답을 버리는 데 영향이 없어요.
        }
    }

    private static String readBody(HttpResponse<InputStream> response) {
        try (InputStream body = response.body()) {
            return new String(body.readNBytes(MAX_BODY_BYTES), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ExternalFetchFailedException();
        }
    }
}
