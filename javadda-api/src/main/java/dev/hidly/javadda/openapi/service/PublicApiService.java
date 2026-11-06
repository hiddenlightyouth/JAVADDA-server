package dev.hidly.javadda.openapi.service;

import dev.hidly.javadda.common.response.ApiEnum;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import dev.hidly.javadda.company.data.repository.CompanyRepository;
import dev.hidly.javadda.openapi.dto.PublicDtos.*;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.posting.data.repository.JobPostingRepository;
import dev.hidly.javadda.skill.service.SkillDictionary;
import dev.hidly.javadda.skill.service.SkillService;
import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 공개 API의 자료예요. 열린 공고, 기업, 스킬 사전, 채용 통계를 외부에 보여줄 모양으로 바꿔요. */
@Service
@Transactional(readOnly = true)
public class PublicApiService {
    public static final int MAX_SIZE = 100;
    private final JobPostingRepository postings;
    private final CompanyRepository companies;
    private final SkillService skills;
    private final String siteUrl;

    public PublicApiService(JobPostingRepository postings, CompanyRepository companies, SkillService skills,
                            @Value("${public-api.site-url:https://javadda.hidly.dev}") String siteUrl) {
        this.postings = postings;
        this.companies = companies;
        this.skills = skills;
        this.siteUrl = siteUrl.endsWith("/") ? siteUrl.substring(0, siteUrl.length() - 1) : siteUrl;
    }

    public Page<Posting> postings(String query, String family, String career, String company, String sort, int page, int size) {
        checkPage(page, size);
        JobFamily familyFilter = ApiEnum.fromNullable(JobFamily.class, family);
        CareerLevel careerFilter = ApiEnum.fromNullable(CareerLevel.class, career);
        String keyword = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        Comparator<JobPosting> order = switch (sort == null || sort.isBlank() ? "recent" : sort.strip().toLowerCase(Locale.ROOT)) {
            case "recent" -> Comparator.comparing(JobPosting::getPostedAt, Comparator.nullsLast(Comparator.reverseOrder()));
            case "deadline" -> Comparator.comparing(JobPosting::getDeadline, Comparator.nullsLast(Comparator.naturalOrder()));
            default -> throw new InvalidParameterException();
        };
        List<Posting> all = openNow().stream()
                .filter(p -> familyFilter == null || p.getFamily() == familyFilter)
                .filter(p -> careerFilter == null || p.getCareer() == careerFilter || p.getCareer() == CareerLevel.ANY)
                .filter(p -> company == null || company.isBlank() || p.getCompany().getId().equals(company.strip()))
                .filter(p -> keyword.isEmpty() || haystack(p).contains(keyword))
                .sorted(order.thenComparing(JobPosting::getId))
                .map(PublicApiService::posting)
                .toList();
        return Page.of(all, page, size);
    }

    public Posting posting(String id) {
        return postings.findWithCompanyById(id).map(PublicApiService::posting).orElseThrow(() -> notFound(ErrorCode.POSTING_NOT_FOUND));
    }

    public Page<Company> companies(String query, String category, int page, int size) {
        checkPage(page, size);
        CompanyCategory categoryFilter = ApiEnum.fromNullable(CompanyCategory.class, category);
        String keyword = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        Map<String, Long> open = openCounts();
        List<Company> all = companies.findAllByOrderByDisplayOrderAsc().stream()
                .filter(c -> categoryFilter == null || c.getCategory() == categoryFilter)
                .filter(c -> keyword.isEmpty() || c.getName().toLowerCase(Locale.ROOT).contains(keyword))
                .map(c -> company(c, open))
                .toList();
        return Page.of(all, page, size);
    }

    public Company company(String id) {
        return companies.findById(id).map(c -> company(c, openCounts())).orElseThrow(() -> notFound(ErrorCode.DATA_NOT_FOUND));
    }

    public List<Skill> skills(String axis) {
        SkillDictionary dictionary = skills.getDictionary();
        return dictionary.names().stream()
                .filter(name -> axis == null || axis.isBlank() || dictionary.axisOf(name).equals(axis.strip()))
                .map(name -> skill(dictionary, name, false))
                .toList();
    }

    public Skill skill(String name) {
        SkillDictionary dictionary = skills.getDictionary();
        String canonical = dictionary.canonical(name);
        if (canonical == null || !dictionary.names().contains(canonical)) throw notFound(ErrorCode.DATA_NOT_FOUND);
        return skill(dictionary, canonical, true);
    }

    public Stats stats() {
        List<JobPosting> open = openNow();
        LocalDateTime now = LocalDateTime.now();
        long total = open.size();
        return new Stats(total,
                open.stream().filter(p -> p.getPostedAt() != null && p.getPostedAt().isAfter(now.minusDays(7))).count(),
                open.stream().filter(p -> p.getDeadline() != null && !p.getDeadline().isBefore(now) && p.getDeadline().isBefore(now.plusDays(7))).count(),
                open.stream().filter(p -> p.getDeadline() == null).count(),
                counts(open, p -> p.getFamily().getValue()),
                counts(open, p -> p.getCareer().getValue()),
                counts(open, p -> p.getCompany().getCategory() == null ? "unknown" : p.getCompany().getCategory().getValue()),
                open.stream().collect(Collectors.groupingBy(p -> p.getCompany().getId(), Collectors.toList())).values().stream()
                        .map(list -> new CompanyCount(list.getFirst().getCompany().getId(), list.getFirst().getCompany().getName(), list.size()))
                        .sorted(Comparator.comparingLong(CompanyCount::count).reversed().thenComparing(CompanyCount::id))
                        .limit(20).toList(),
                skillCounts(open, JobPosting::getRequired, total),
                skillCounts(open, JobPosting::getPreferred, total),
                now);
    }

    /** 닫지 않았고 마감이 지나지 않은 공고예요. 수집이 늦어 아직 닫지 못한 공고는 빼요. */
    private List<JobPosting> openNow() {
        LocalDateTime now = LocalDateTime.now();
        return postings.findOpenWithCompany().stream().filter(p -> p.getDeadline() == null || !p.getDeadline().isBefore(now)).toList();
    }

    private static List<Count> counts(List<JobPosting> open, Function<JobPosting, String> key) {
        return open.stream().collect(Collectors.groupingBy(key, Collectors.counting())).entrySet().stream()
                .map(e -> new Count(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(Count::count).reversed().thenComparing(Count::key))
                .toList();
    }

    private List<SkillCount> skillCounts(List<JobPosting> open, Function<JobPosting, List<String>> skillsOf, long total) {
        SkillDictionary dictionary = skills.getDictionary();
        return open.stream()
                .flatMap(p -> skillsOf.apply(p).stream().map(s -> Objects.requireNonNullElse(dictionary.canonical(s), s)).distinct())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting())).entrySet().stream()
                .map(e -> new SkillCount(e.getKey(), e.getValue(), total == 0 ? 0 : Math.round(e.getValue() * 1000d / total) / 1000d))
                .sorted(Comparator.comparingLong(SkillCount::count).reversed().thenComparing(SkillCount::skill))
                .limit(30).toList();
    }

    private Map<String, Long> openCounts() {
        return openNow().stream().collect(Collectors.groupingBy(p -> p.getCompany().getId(), Collectors.counting()));
    }

    private Company company(dev.hidly.javadda.company.data.entity.Company c, Map<String, Long> open) {
        String logo = c.getLogo() == null || c.getLogo().isBlank() ? null : c.getLogo().startsWith("/") ? siteUrl + c.getLogo() : c.getLogo();
        return new Company(c.getId(), c.getName(), logo, c.getIndustry(), c.getCategory(), c.getSite(), c.getTechBlog(),
                open.getOrDefault(c.getId(), 0L).intValue());
    }

    private static Skill skill(SkillDictionary dictionary, String name, boolean withCourses) {
        return new Skill(name, dictionary.axisOf(name),
                dictionary.termsOf(name).stream().filter(t -> !t.equalsIgnoreCase(name)).sorted().toList(),
                dictionary.knownShareOf(name), dictionary.knownChangeOf(name), withCourses ? dictionary.coursesFor(name) : null);
    }

    private static Posting posting(JobPosting p) {
        return new Posting(p.getId(), new CompanyRef(p.getCompany().getId(), p.getCompany().getName()), p.getTitle(), p.getFamily(),
                p.getCareer(), p.getLocation(), p.getPostedAt(), p.getDeadline(), p.getRequired(), p.getPreferred(), p.getSummary(),
                p.getUrl(), p.getSource(), p.getClosedAt());
    }

    private static String haystack(JobPosting p) {
        return String.join(" ", p.getCompany().getName(), p.getTitle(), p.getLocation(), String.join(" ", p.getRequired()),
                String.join(" ", p.getPreferred())).toLowerCase(Locale.ROOT);
    }

    private static void checkPage(int page, int size) {
        if (page < 0 || page > 100000 || size < 1 || size > MAX_SIZE) throw new InvalidParameterException();
    }

    private static GlobalException notFound(ErrorCode code) { return new GlobalException(code) {}; }
}
