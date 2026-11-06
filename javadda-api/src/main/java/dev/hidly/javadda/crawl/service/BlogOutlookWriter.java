package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.blog.data.model.OutlookSkillDto;
import dev.hidly.javadda.blog.data.model.OutlookThemeDto;
import dev.hidly.javadda.blog.data.entity.BlogOutlook;
import dev.hidly.javadda.blog.service.BlogService;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.service.CompanyService;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.service.PostingService;
import dev.hidly.javadda.skill.service.SkillDictionary;
import dev.hidly.javadda.skill.service.SkillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 모든 기업 기술 블로그를 묶어 총정리(`BlogOutlook`)를 써요. 최근 넉 달의 글, 주제마다 몇 곳이 썼는지와 늘고 있는지,
 * 열린 공고가 많이 적은 역량을 AI에 보내고, 요즘 기업들의 고민과 따라가려면 필요한 역량을 받아요.
 * 주제의 기업과 늘고 있는지, 역량의 공고 수는 AI가 아니라 서버가 센 값을 붙여요. AI를 쓸 수 없으면 쓰지 않고, 화면이 글에서 계산해요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BlogOutlookWriter {
    /** 이 기간(일) 안의 글로 써요. 화면의 주제 흐름(RECENT_DAYS)과 같아요. */
    private static final int RECENT_DAYS = 120;
    /** 새 글이 없어도 이만큼(일) 지나면 다시 써요. */
    private static final int REFRESH_DAYS = 7;
    private static final int MAX_POSTS = 60;
    private static final int MAX_THEMES = 3;
    private static final int MAX_SKILLS = 8;
    private static final int MAX_DEMAND = 25;
    private static final Set<String> THEMES = Set.of("ai-agent", "ai-dev", "ai-platform", "ai-model", "llm-cost", "data-platform",
            "db-ops", "infra", "observability", "frontend", "architecture", "test-auto", "recommend", "search");
    private static final Pattern SPECIAL = Pattern.compile("\\s*[\\u2014\\u2013\\u00b7\\u2192\\u2190\\u21d2]\\s*");

    private final BlogService blogService;
    private final CompanyService companyService;
    private final PostingService postingService;
    private final SkillService skillService;
    private final AiService aiService;

    record ThemeStat(String theme, List<String> companies, int posts, boolean rising) {
    }

    record InputPost(String company, String date, String title, String summary, List<String> themes) {
    }

    record InputTheme(String theme, int companies, int posts, boolean rising) {
    }

    record InputSkill(String skill, int postings) {
    }

    record OutlookInput(String today, int companies, List<InputTheme> themes, List<InputPost> posts, List<InputSkill> demand) {
    }

    record AiTheme(String theme, String concern, String prepare) {
    }

    record AiSkill(String skill, String reason) {
    }

    record AiOutlook(String headline, String summary, List<AiTheme> themes, List<AiSkill> skills) {
    }

    /** 새 글이 있었거나, 아직 없거나, 오래되었으면 새로 써요. */
    public void refreshIfNeeded(boolean added, Optional<AiService.AiModel> model) {
        Optional<LocalDateTime> last = blogService.findOutlookGeneratedAt();
        boolean old = last.map(time -> ChronoUnit.DAYS.between(time, LocalDateTime.now()) >= REFRESH_DAYS).orElse(true);
        if (added || old) {
            write(model);
        }
    }

    /** 총정리를 써서 저장해요. 쓸 글이 없거나 AI가 답하지 않으면 그대로 둬요. */
    public void write(Optional<AiService.AiModel> model) {
        LocalDate today = LocalDate.now();
        List<BlogService.CompanyPost> posts = blogService.findPostsSince(today.minusDays(RECENT_DAYS));
        if (posts.isEmpty()) {
            return;
        }
        Map<String, ThemeStat> stats = themeStats(posts, today);
        Map<String, Integer> demand = postingDemand();
        Map<String, String> names = new HashMap<>();
        for (BlogService.CompanyPost post : posts) {
            names.computeIfAbsent(post.companyId(), id -> companyService.findCompany(id).map(Company::getName).orElse(id));
        }

        OutlookInput input = new OutlookInput(
                today.toString(),
                names.size(),
                stats.values().stream().map(stat -> new InputTheme(stat.theme(), stat.companies().size(), stat.posts(), stat.rising())).toList(),
                posts.stream().limit(MAX_POSTS)
                        .map(post -> new InputPost(names.get(post.companyId()), post.date().toString(), post.title(), post.summary(), post.themes()))
                        .toList(),
                demand.entrySet().stream().limit(MAX_DEMAND).map(entry -> new InputSkill(entry.getKey(), entry.getValue())).toList());

        Optional<AiOutlook> reply = aiService.generate(model, "blog-outlook", input, AiOutlook.class, 3000);
        if (reply.isEmpty() || reply.get().headline() == null || reply.get().headline().isBlank()) {
            log.info("[outlook] AI가 총정리를 쓰지 못해 그대로 둬요");
            return;
        }
        AiOutlook outlook = reply.get();
        List<OutlookThemeDto> themes = (outlook.themes() == null ? List.<AiTheme>of() : outlook.themes()).stream()
                .filter(theme -> theme != null && stats.containsKey(theme.theme()) && theme.concern() != null)
                .filter(distinctBy(AiTheme::theme))
                .limit(MAX_THEMES)
                .map(theme -> {
                    ThemeStat stat = stats.get(theme.theme());
                    return OutlookThemeDto.builder()
                            .theme(theme.theme())
                            .concern(clean(theme.concern()))
                            .prepare(clean(theme.prepare()))
                            .companies(stat.companies())
                            .rising(stat.rising())
                            .build();
                })
                .toList();
        if (themes.isEmpty()) {
            log.info("[outlook] AI가 고른 주제가 없어 그대로 둬요");
            return;
        }
        SkillDictionary dictionary = skillService.getDictionary();
        List<OutlookSkillDto> skills = (outlook.skills() == null ? List.<AiSkill>of() : outlook.skills()).stream()
                .filter(skill -> skill != null && skill.skill() != null && !skill.skill().isBlank())
                .map(skill -> new AiSkill(dictionary.canonical(skill.skill().strip()), skill.reason()))
                .filter(distinctBy(AiSkill::skill))
                .limit(MAX_SKILLS)
                .map(skill -> OutlookSkillDto.builder()
                        .skill(skill.skill())
                        .reason(clean(skill.reason()))
                        .postings(demand.getOrDefault(skill.skill(), 0))
                        .build())
                .toList();

        blogService.saveOutlook(BlogOutlook.builder()
                .headline(trim(clean(outlook.headline()), 500))
                .summary(clean(outlook.summary()))
                .themes(new ArrayList<>(themes))
                .skills(new ArrayList<>(skills))
                .generatedAt(LocalDateTime.now())
                .build());
        log.info("[outlook] 총정리를 새로 썼어요: 주제 {}개, 역량 {}개", themes.size(), skills.size());
    }

    /** 주제마다 쓴 기업과 글 수, 최근 두 달이 그 전 두 달보다 많은지예요. 많은 기업이 쓴 순서예요. */
    private static Map<String, ThemeStat> themeStats(List<BlogService.CompanyPost> posts, LocalDate today) {
        Map<String, LinkedHashSet<String>> companies = new HashMap<>();
        Map<String, int[]> counts = new HashMap<>();
        for (BlogService.CompanyPost post : posts) {
            boolean recent = ChronoUnit.DAYS.between(post.date(), today) <= RECENT_DAYS / 2;
            for (String theme : post.themes()) {
                if (!THEMES.contains(theme)) {
                    continue;
                }
                companies.computeIfAbsent(theme, key -> new LinkedHashSet<>()).add(post.companyId());
                counts.computeIfAbsent(theme, key -> new int[2])[recent ? 0 : 1]++;
            }
        }
        Map<String, ThemeStat> stats = new LinkedHashMap<>();
        companies.keySet().stream()
                .map(theme -> {
                    int[] count = counts.get(theme);
                    return new ThemeStat(theme, List.copyOf(companies.get(theme)), count[0] + count[1], count[0] >= 2 && count[0] > count[1]);
                })
                .sorted(Comparator.comparingInt((ThemeStat stat) -> stat.companies().size()).reversed()
                        .thenComparing(Comparator.comparingInt(ThemeStat::posts).reversed()))
                .forEach(stat -> stats.put(stat.theme(), stat));
        return stats;
    }

    /** 열린 공고가 필수나 우대로 적은 역량과 그 공고 수예요. 많은 순서예요. */
    private Map<String, Integer> postingDemand() {
        SkillDictionary dictionary = skillService.getDictionary();
        Map<String, Integer> counts = new HashMap<>();
        for (JobPosting posting : postingService.getAllPostingEntities()) {
            Set<String> skills = new LinkedHashSet<>();
            for (String skill : posting.getRequired()) skills.add(dictionary.canonical(skill));
            for (String skill : posting.getPreferred()) skills.add(dictionary.canonical(skill));
            for (String skill : skills) counts.merge(skill, 1, Integer::sum);
        }
        Map<String, Integer> sorted = new LinkedHashMap<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(entry -> sorted.put(entry.getKey(), entry.getValue()));
        return sorted;
    }

    private static <T> java.util.function.Predicate<T> distinctBy(java.util.function.Function<T, Object> key) {
        Set<Object> seen = new java.util.HashSet<>();
        return item -> seen.add(Objects.requireNonNull(key.apply(item)));
    }

    private static String clean(String text) {
        return text == null ? "" : SPECIAL.matcher(text.strip()).replaceAll(", ");
    }

    private static String trim(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
