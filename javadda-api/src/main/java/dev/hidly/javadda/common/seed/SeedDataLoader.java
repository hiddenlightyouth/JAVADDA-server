package dev.hidly.javadda.common.seed;

import dev.hidly.javadda.blog.data.model.BlogConcernDto;
import dev.hidly.javadda.blog.data.entity.BlogDigest;
import dev.hidly.javadda.blog.data.entity.BlogPost;
import dev.hidly.javadda.blog.data.repository.BlogDigestRepository;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.data.repository.CompanyRepository;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import dev.hidly.javadda.crawl.data.repository.CrawlSourceRepository;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.posting.data.enums.PostingOrigin;
import dev.hidly.javadda.posting.data.enums.PostingSource;
import dev.hidly.javadda.posting.data.repository.JobPostingRepository;
import dev.hidly.javadda.skill.data.entity.Course;
import dev.hidly.javadda.skill.data.entity.Skill;
import dev.hidly.javadda.skill.data.repository.CourseRepository;
import dev.hidly.javadda.skill.data.repository.SkillRepository;
import dev.hidly.javadda.skill.service.SkillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 처음 띄울 때 기업, 스킬 사전, 강의, 공고, 기술 블로그 요약, 모으는 곳(공고와 블로그)을 `resources/seed`의 JSON으로 채워요.
 * 테이블마다 비어 있을 때만 넣어서, 운영에서 고친 값을 덮지 않아요. 공고의 올린 날과 마감은 넣는 날을 기준으로 계산해요.
 * 자료는 프론트엔드 `gap.ts`와 `blogs.ts`의 목 자료에서 옮겼어요. 끄려면 SEED_ENABLED=false예요.
 */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class SeedDataLoader implements ApplicationRunner {
    private final ObjectMapper objectMapper;
    private final CompanyRepository companyRepository;
    private final SkillRepository skillRepository;
    private final CourseRepository courseRepository;
    private final JobPostingRepository jobPostingRepository;
    private final BlogDigestRepository blogDigestRepository;
    private final SkillService skillService;
    private final CrawlSourceRepository crawlSourceRepository;

    @Value("${seed.enabled:true}")
    private boolean enabled;

    record CompanySeed(String id, String name, String initial, String logo, String industry, String site, String techBlog, String category) {
    }

    record SkillSeed(String name, String axis, Double share, Integer change, List<String> aliases) {
    }

    record CourseSeed(String id, String skill, String title, String provider, String level, Integer hours, String url) {
    }

    record PostingSeed(String id, String companyId, String title, String family, String career, String location,
                       List<String> required, List<String> preferred, String summary, String source, String url,
                       int postedDaysAgo, Integer deadlineDaysLater) {
    }

    record PostSeed(String id, String date, String title, String url, String summary, List<String> themes, List<String> skills) {
    }

    record CrawlSourceSeed(String companyId, String kind, String target, String label) {
    }

    record BlogSeed(String companyId, String blog, String platform, String headline, String analysis,
                    List<BlogConcernDto> concerns, List<String> interview, List<PostSeed> posts) {
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        seedCompanies();
        seedSkills();
        seedCourses();
        seedPostings();
        seedBlogs();
        seedCrawlSources();
        skillService.refresh();
    }

    private <T> List<T> read(String file, TypeReference<List<T>> type) {
        try (InputStream input = new ClassPathResource("seed/" + file).getInputStream()) {
            return objectMapper.readValue(input, type);
        } catch (IOException e) {
            throw new IllegalStateException("시드 파일을 읽지 못했어요: " + file, e);
        }
    }

    private static Company companyOf(CompanySeed seed, int order) {
        return Company.builder()
                .id(seed.id())
                .name(seed.name())
                .initial(seed.initial())
                .logo(seed.logo())
                .industry(seed.industry())
                .site(seed.site())
                .techBlog(seed.techBlog())
                .category(CompanyCategory.from(seed.category()))
                .displayOrder(order)
                .build();
    }

    private void seedCompanies() {
        List<CompanySeed> seeds = read("companies.json", new TypeReference<>() {});
        if (companyRepository.count() > 0) {
            // 이미 시드를 넣은 DB에도 새로 더한 기업은 넣고, 기업의 빈 분류는 채워요. 고쳐 둔 분류는 건드리지 않아요.
            for (int index = 0; index < seeds.size(); index++) {
                CompanySeed seed = seeds.get(index);
                Optional<Company> found = companyRepository.findById(seed.id());
                if (found.isEmpty()) {
                    companyRepository.save(companyOf(seed, index));
                } else if (found.get().getCategory() == null) {
                    found.get().setCategory(CompanyCategory.from(seed.category()));
                    companyRepository.save(found.get());
                }
            }
            return;
        }
        companyRepository.saveAll(IntStream.range(0, seeds.size()).mapToObj(index -> companyOf(seeds.get(index), index)).toList());
        log.info("[seedCompanies] 기업 {}곳 등록", seeds.size());
    }

    private void seedSkills() {
        if (skillRepository.count() > 0) {
            return;
        }
        List<SkillSeed> seeds = read("skills.json", new TypeReference<>() {});
        skillRepository.saveAll(seeds.stream().map(seed -> {
            Set<String> aliases = seed.aliases() == null ? new HashSet<>() : seed.aliases().stream()
                    .map(alias -> alias.toLowerCase(Locale.ROOT))
                    .filter(alias -> !alias.equals(seed.name().toLowerCase(Locale.ROOT)))
                    .collect(Collectors.toCollection(HashSet::new));
            return Skill.builder()
                    .name(seed.name())
                    .axis(seed.axis())
                    .marketShare(seed.share())
                    .marketChange(seed.change())
                    .aliases(aliases)
                    .build();
        }).toList());
        log.info("[seedSkills] 스킬 {}개 등록", seeds.size());
    }

    private void seedCourses() {
        if (courseRepository.count() > 0) {
            return;
        }
        List<CourseSeed> seeds = read("courses.json", new TypeReference<>() {});
        courseRepository.saveAll(seeds.stream().map(seed -> Course.builder()
                .id(seed.id())
                .skill(seed.skill())
                .title(seed.title())
                .provider(seed.provider())
                .courseLevel(seed.level())
                .hours(seed.hours())
                .url(seed.url())
                .build()).toList());
        log.info("[seedCourses] 강의 {}개 등록", seeds.size());
    }

    private void seedPostings() {
        if (jobPostingRepository.count() > 0) {
            return;
        }
        List<PostingSeed> seeds = read("postings.json", new TypeReference<>() {});
        LocalDateTime now = LocalDateTime.now();
        jobPostingRepository.saveAll(seeds.stream().map(seed -> JobPosting.builder()
                .id(seed.id())
                .company(companyRepository.getReferenceById(seed.companyId()))
                .title(seed.title())
                .family(JobFamily.from(seed.family()))
                .career(CareerLevel.from(seed.career()))
                .location(seed.location())
                .postedAt(now.minusDays(seed.postedDaysAgo()))
                .deadline(seed.deadlineDaysLater() == null ? null : now.plusDays(seed.deadlineDaysLater()))
                .required(seed.required())
                .preferred(seed.preferred())
                .summary(seed.summary())
                .source(PostingSource.from(seed.source()))
                .url(seed.url())
                .origin(PostingOrigin.SEED)
                .build()).toList());
        log.info("[seedPostings] 공고 {}개 등록", seeds.size());
    }

    private void seedBlogs() {
        if (blogDigestRepository.count() > 0) {
            return;
        }
        List<BlogSeed> seeds = read("blogs.json", new TypeReference<>() {});
        List<String> order = companyRepository.findAllByOrderByDisplayOrderAsc().stream().map(Company::getId).toList();
        blogDigestRepository.saveAll(seeds.stream().map(seed -> BlogDigest.builder()
                .companyId(seed.companyId())
                .blog(seed.blog())
                .platform(seed.platform())
                .headline(seed.headline())
                .analysis(seed.analysis())
                .concerns(seed.concerns())
                .interview(seed.interview())
                .posts(seed.posts().stream().map(post -> BlogPost.builder()
                        .id(post.id())
                        .title(post.title())
                        .url(post.url())
                        .publishedOn(LocalDate.parse(post.date()))
                        .summary(post.summary())
                        .themes(post.themes())
                        .skills(post.skills())
                        .build()).collect(Collectors.toList()))
                .displayOrder(order.indexOf(seed.companyId()))
                .build()).toList());
        log.info("[seedBlogs] 기술 블로그 {}곳 등록", seeds.size());
    }

    private static CrawlSource sourceOf(CrawlSourceSeed seed) {
        return CrawlSource.builder()
                .companyId(seed.companyId())
                .kind(CrawlKind.valueOf(seed.kind()))
                .target(seed.target() == null || seed.target().isBlank() ? null : seed.target())
                .label(seed.label() == null || seed.label().isBlank() ? null : seed.label())
                .enabled(true)
                .build();
    }

    private void seedCrawlSources() {
        if (crawlSourceRepository.count() > 0) {
            // 이미 시드를 넣은 DB에도 새로 더한 출처는 넣어요. 지운 출처를 되살리지 않게 공고 출처만, 기업과 종류로 찾아요.
            for (CrawlSourceSeed seed : read("crawl-sources.json", new TypeReference<List<CrawlSourceSeed>>() {})) {
                CrawlKind kind = CrawlKind.valueOf(seed.kind());
                if (!kind.isBlog() && !crawlSourceRepository.existsByCompanyIdAndKind(seed.companyId(), kind)) {
                    crawlSourceRepository.save(sourceOf(seed));
                    log.info("[seedCrawlSources] 출처 등록: {} {}", seed.companyId(), kind);
                }
            }
            return;
        }
        List<CrawlSourceSeed> seeds = read("crawl-sources.json", new TypeReference<>() {});
        crawlSourceRepository.saveAll(seeds.stream().map(SeedDataLoader::sourceOf).toList());
        log.info("[seedCrawlSources] 모으는 곳 {}개 등록", seeds.size());
    }
}
