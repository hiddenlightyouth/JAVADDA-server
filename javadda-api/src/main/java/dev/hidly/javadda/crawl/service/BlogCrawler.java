package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.infra.crawl.CrawlHttp;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.blog.data.model.BlogConcernDto;
import dev.hidly.javadda.blog.data.entity.BlogPost;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.skill.service.SkillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 기술 블로그의 RSS나 Atom 피드에서 새 글을 모아요. 새 글은 AI가 요약하고 주제와 기술을 붙이고,
 * 새 글이 있으면 그 기업의 요즘 고민 분석도 다시 써요. AI를 쓸 수 없으면 본문 앞부분과 스킬 사전으로 채워요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BlogCrawler {
    private static final int MAX_TEXT = 6000;
    private static final int RECENT_FOR_ANALYSIS = 15;
    private static final Set<String> THEMES = Set.of("ai-agent", "ai-dev", "ai-platform", "ai-model", "llm-cost", "data-platform",
            "db-ops", "infra", "observability", "frontend", "architecture", "test-auto", "recommend", "search");
    /** AI 없이 주제를 어림하는 낱말이에요. 앞에 있는 것부터 봐요. */
    private static final Map<String, String> THEME_WORDS = new LinkedHashMap<>();

    static {
        THEME_WORDS.put("(?i)(에이전트|agent)", "ai-agent");
        THEME_WORDS.put("(?i)(llm|gpt|생성형|프롬프트|ai )", "ai-model");
        THEME_WORDS.put("(?i)(추천|개인화|recommend)", "recommend");
        THEME_WORDS.put("(?i)(검색|search|elasticsearch)", "search");
        THEME_WORDS.put("(?i)(테스트|test|qa)", "test-auto");
        THEME_WORDS.put("(?i)(장애|모니터링|관측|observability|로그)", "observability");
        THEME_WORDS.put("(?i)(mysql|postgres|db|데이터베이스|쿼리)", "db-ops");
        THEME_WORDS.put("(?i)(파이프라인|spark|kafka|데이터 플랫폼|airflow)", "data-platform");
        THEME_WORDS.put("(?i)(react|프론트|ios|android|웹|앱 )", "frontend");
        THEME_WORDS.put("(?i)(kubernetes|쿠버네티스|인프라|성능|aws|클라우드)", "infra");
    }

    private final CrawlHttp http;
    private final BlogService blogService;
    private final SkillService skillService;
    private final AiService aiService;
    private final CrawlProperties properties;

    record PostInput(String company, String title, String text) {
    }

    record AiPost(String summary, List<String> themes, List<String> skills) {
    }

    record DigestPost(String id, String date, String title, String summary, List<String> themes) {
    }

    record DigestInput(String company, List<DigestPost> posts) {
    }

    record AiDigest(String headline, String analysis, List<BlogConcernDto> concerns, List<String> interview) {
    }

    /** 새로 더한 글 수를 돌려줘요. */
    public int crawl(CrawlSource source, Company company, Optional<AiService.AiModel> model) {
        List<FeedParser.FeedItem> items = FeedParser.parse(http.get(source.getTarget(),
                "application/rss+xml, application/atom+xml, application/xml, text/xml"));
        Set<String> known = blogService.findPostUrls(company.getId());
        List<FeedParser.FeedItem> fresh = items.stream()
                .filter(item -> !known.contains(item.url()))
                .sorted(Comparator.comparing(FeedParser.FeedItem::publishedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(properties.maxNewPostsPerBlog())
                .toList();
        if (fresh.isEmpty()) {
            return 0;
        }

        List<BlogPost> posts = new ArrayList<>();
        for (FeedParser.FeedItem item : fresh) {
            String text = PageText.limit(PageText.fromHtml(item.content()), MAX_TEXT);
            posts.add(summarize(company.getName(), item, text, model));
        }
        String blogUrl = company.getTechBlog() == null ? source.getTarget() : company.getTechBlog();
        int added = blogService.addPosts(company.getId(), blogUrl, source.getLabel(), company.getDisplayOrder(), posts);
        if (added > 0) {
            rewriteAnalysis(company, model);
        }
        log.info("[crawl] {} 블로그 새 글 {}개", company.getId(), added);
        return added;
    }

    private BlogPost summarize(String companyName, FeedParser.FeedItem item, String text, Optional<AiService.AiModel> model) {
        Optional<AiPost> reply = aiService.generate(model, "blog-post", new PostInput(companyName, item.title(), text), AiPost.class, 1500);
        String summary;
        List<String> themes;
        List<String> skills;
        if (reply.isPresent() && reply.get().summary() != null && !reply.get().summary().isBlank()) {
            summary = reply.get().summary().strip();
            themes = reply.get().themes() == null ? List.of() : reply.get().themes().stream().filter(THEMES::contains).distinct().limit(3).toList();
            skills = reply.get().skills() == null ? List.of() : reply.get().skills().stream()
                    .map(skill -> skillService.getDictionary().canonical(skill)).distinct().limit(6).toList();
        } else {
            summary = firstSentences(text);
            themes = themesByWords(item.title() + " " + text);
            skills = skillService.getDictionary().findIn(item.title() + "\n" + text).stream().limit(6).toList();
        }
        LocalDate date = item.publishedAt() == null ? LocalDate.now() : item.publishedAt().toLocalDate();
        return BlogPost.builder()
                .id(postIdOf(item.url()))
                .title(trim(item.title(), 500))
                .url(trim(item.url(), 1000))
                .publishedOn(date)
                .summary(trim(summary, 1000))
                .themes(new ArrayList<>(themes))
                .skills(new ArrayList<>(skills))
                .build();
    }

    private void rewriteAnalysis(Company company, Optional<AiService.AiModel> model) {
        List<BlogPost> recent = blogService.findRecentPosts(company.getId(), RECENT_FOR_ANALYSIS);
        DigestInput input = new DigestInput(company.getName(), recent.stream()
                .map(post -> new DigestPost(post.getId(), post.getPublishedOn().toString(), post.getTitle(), post.getSummary(), post.getThemes()))
                .toList());
        aiService.generate(model, "blog-digest", input, AiDigest.class, 3000).ifPresent(digest -> {
            Set<String> ids = recent.stream().map(BlogPost::getId).collect(Collectors.toSet());
            List<BlogConcernDto> concerns = digest.concerns() == null ? List.of() : digest.concerns().stream()
                    .filter(concern -> concern != null && concern.getTitle() != null)
                    .peek(concern -> concern.setPosts(concern.getPosts() == null ? List.of()
                            : concern.getPosts().stream().filter(ids::contains).toList()))
                    .toList();
            blogService.updateAnalysis(company.getId(),
                    digest.headline() == null ? "" : trim(digest.headline().strip(), 500),
                    digest.analysis() == null ? "" : digest.analysis().strip(),
                    concerns,
                    digest.interview() == null ? List.of() : digest.interview());
        });
    }

    private static List<String> themesByWords(String text) {
        return THEME_WORDS.entrySet().stream()
                .filter(entry -> java.util.regex.Pattern.compile(entry.getKey()).matcher(text).find())
                .map(Map.Entry::getValue)
                .limit(2)
                .toList();
    }

    private static String firstSentences(String text) {
        String clean = text.replaceAll("\\s+", " ").strip();
        String[] sentences = clean.split("(?<=[.!?。])\\s+");
        String summary = sentences.length >= 2 ? sentences[0] + " " + sentences[1] : clean;
        return summary.length() <= 200 ? summary : summary.substring(0, 197) + "...";
    }

    static String postIdOf(String url) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));
            return "post-" + HexFormat.of().formatHex(hash).substring(0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String trim(String value, int max) {
        String text = value == null ? "" : value;
        return text.length() <= max ? text : text.substring(0, max);
    }
}
