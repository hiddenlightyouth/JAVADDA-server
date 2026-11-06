package dev.hidly.javadda.posting.service;

import dev.hidly.javadda.common.response.ApiEnum;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.company.service.CompanyService;
import dev.hidly.javadda.posting.data.dto.PostingResponseDto;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.posting.data.enums.PostingOrigin;
import dev.hidly.javadda.posting.data.enums.PostingSource;
import dev.hidly.javadda.posting.data.enums.PostingSort;
import dev.hidly.javadda.posting.data.exception.PostingNotFoundException;
import dev.hidly.javadda.posting.data.repository.JobPostingRepository;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.resume.service.ResumeService;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PostingService {
    /** 마감이 없는 공고(상시 채용)는 마감 임박순에서 맨 뒤예요. */
    private static final LocalDateTime NO_DEADLINE = LocalDateTime.MAX;

    private final JobPostingRepository jobPostingRepository;
    private final ResumeService resumeService;
    private final AuthService authService;
    private final FitCalculator fitCalculator;
    private final CompanyService companyService;

    // ---------- 다른 도메인이 쓰는 조회 ----------

    @Transactional(readOnly = true)
    public JobPosting getPostingEntity(String id) {
        return jobPostingRepository.findWithCompanyById(id)
                .orElseThrow(PostingNotFoundException::new);
    }

    /** 열려 있는 공고 전부예요. 리포트의 다른 공고 추천에 써요. */
    @Transactional(readOnly = true)
    public List<JobPosting> getAllPostingEntities() {
        return jobPostingRepository.findOpenWithCompany();
    }

    /** 채용 페이지에서 모은 공고를 저장해요. 같은 아이디가 있으면 내용을 새로 바꾸고 다시 열어요. */
    @Transactional
    public void saveCrawledPosting(JobPosting posting, String companyId) {
        posting.setCompany(companyService.getCompanyReference(companyId));
        posting.setOrigin(PostingOrigin.CRAWL);
        posting.setClosedAt(null);
        jobPostingRepository.save(posting);
    }

    /** 모은 공고의 원문 주소를 채용 페이지의 지금 주소로 바꿔요. */
    @Transactional
    public void refreshUrls(Map<String, String> urls) {
        if (urls.isEmpty()) {
            return;
        }
        for (JobPosting posting : jobPostingRepository.findAllById(urls.keySet())) {
            String url = urls.get(posting.getId());
            if (url != null && !url.isBlank() && !url.equals(posting.getUrl())) {
                posting.setUrl(url.length() <= 1000 ? url : url.substring(0, 1000));
            }
        }
    }

    /**
     * 실제 공고를 모으기 시작하면 보기 공고(SEED)를 모두 닫아요. 보기 공고의 원문 주소는 회사 채용 첫 화면이라, 실제 공고와 섞이면 헷갈려요.
     * 닫은 수를 돌려줘요.
     */
    @Transactional
    public int closeSeedPostings() {
        LocalDateTime now = LocalDateTime.now();
        int closed = 0;
        for (JobPosting posting : jobPostingRepository.findOpenWithCompany()) {
            if (posting.getOrigin() != PostingOrigin.CRAWL) {
                posting.setClosedAt(now);
                closed++;
            }
        }
        return closed;
    }

    /**
     * 채용 페이지의 지금 목록에 맞춰 기업의 공고를 열고 닫아요. 목록에 없는 모은 공고는 닫고, 있는 것은 다시 열어요.
     * 실제 공고가 하나라도 있으면 그 기업의 보기 공고(SEED)는 닫아요. 닫은 공고 수를 돌려줘요.
     */
    @Transactional
    public int syncCrawledPostings(String companyId, Set<String> openIds) {
        LocalDateTime now = LocalDateTime.now();
        int closed = 0;
        for (JobPosting posting : jobPostingRepository.findAllByCompanyId(companyId)) {
            boolean crawled = posting.getOrigin() == PostingOrigin.CRAWL;
            boolean open = crawled ? openIds.contains(posting.getId()) : openIds.isEmpty();
            if (open && posting.getClosedAt() != null && crawled) {
                posting.setClosedAt(null);
            } else if (!open && posting.getClosedAt() == null) {
                posting.setClosedAt(now);
                closed++;
            }
        }
        return closed;
    }

    /**
     * 고용24와 공공기관 공고를 닫아요. 목록을 다 읽지 않아서 목록에 없다고 닫을 수 없으니, 마감이 지났거나
     * 마감일 없이 올린 지 오래된 공고를 닫아요. 닫은 수를 돌려줘요.
     */
    @Transactional
    public int closeExpiredBoardPostings(int maxOpenDays) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime oldest = now.minusDays(maxOpenDays);
        int closed = 0;
        for (JobPosting posting : jobPostingRepository.findOpenWithCompany()) {
            boolean board = posting.getOrigin() == PostingOrigin.CRAWL && posting.getSource() != PostingSource.COMPANY;
            boolean expired = posting.getDeadline() == null ? posting.getPostedAt().isBefore(oldest) : posting.getDeadline().isBefore(now);
            if (board && expired) {
                posting.setClosedAt(now);
                closed++;
            }
        }
        return closed;
    }

    /** 그 기업의 열린 공고 제목과 소개예요. 기업을 분류할 때 읽어요. */
    @Transactional(readOnly = true)
    public List<String> openPostingTexts(String companyId, int limit) {
        return jobPostingRepository.findAllByCompanyId(companyId).stream()
                .filter(posting -> posting.getClosedAt() == null)
                .limit(limit)
                .map(posting -> posting.getTitle() + ": " + posting.getSummary())
                .toList();
    }

    /** 그 기업에 같은 제목(띄어쓰기 무시)의 열린 공고가 있는지예요. 출처가 달라도 같은 공고를 두 번 올리지 않아요. */
    @Transactional(readOnly = true)
    public boolean hasOpenPosting(String companyId, String title) {
        String wanted = title == null ? "" : title.replaceAll("\\s", "");
        return jobPostingRepository.findAllByCompanyId(companyId).stream()
                .anyMatch(posting -> posting.getClosedAt() == null && posting.getTitle().replaceAll("\\s", "").equals(wanted));
    }

    // ---------- API ----------

    /**
     * 공고 목록이에요. 검색어는 기업 이름, 공고 제목, 지역, 스킬에서 찾아요.
     * 경력을 고르면 그 경력과 경력 무관 공고가 나와요. 로그인했고 대표 이력서가 있으면 적합도를 같이 돌려줘요.
     */
    @Transactional(readOnly = true)
    public GlobalResponse<List<PostingResponseDto>> getPostings(Optional<String> email, String query, String family,
                                                                String career, String sort) {
        JobFamily familyFilter = ApiEnum.fromNullable(JobFamily.class, family);
        CareerLevel careerFilter = ApiEnum.fromNullable(CareerLevel.class, career);
        PostingSort sortBy = sort == null || sort.isBlank() ? PostingSort.RECENT : ApiEnum.from(PostingSort.class, sort);
        String keyword = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);

        Optional<Resume> resume = email.map(authService::getUserEntity).flatMap(resumeService::findPrimaryResume);
        Map<String, Integer> levels = resume.map(fitCalculator::levelsOf).orElse(Map.of());
        int skillCount = resume.map(item -> item.getSkills().size()).orElse(0);

        List<PostingResponseDto> postings = jobPostingRepository.findOpenWithCompany().stream()
                .filter(posting -> familyFilter == null || posting.getFamily() == familyFilter)
                .filter(posting -> careerFilter == null || posting.getCareer() == careerFilter || posting.getCareer() == CareerLevel.ANY)
                .filter(posting -> keyword.isEmpty() || haystackOf(posting).contains(keyword))
                .map(posting -> PostingResponseDto.of(posting, fitCalculator.fitOf(posting, levels, skillCount)))
                .sorted(comparatorOf(sortBy))
                .toList();

        return GlobalResponse.ok(postings);
    }

    @Transactional(readOnly = true)
    public GlobalResponse<PostingResponseDto> getPosting(Optional<String> email, String id) {
        JobPosting posting = getPostingEntity(id);
        Integer fitScore = email.map(authService::getUserEntity)
                .flatMap(resumeService::findPrimaryResume)
                .map(resume -> fitCalculator.fitOf(posting, resume))
                .orElse(null);

        return GlobalResponse.ok(PostingResponseDto.of(posting, fitScore));
    }

    private static String haystackOf(JobPosting posting) {
        return String.join(" ",
                posting.getCompany().getName(),
                posting.getTitle(),
                posting.getLocation(),
                String.join(" ", posting.getRequired()),
                String.join(" ", posting.getPreferred())
        ).toLowerCase(Locale.ROOT);
    }

    private static Comparator<PostingResponseDto> comparatorOf(PostingSort sort) {
        Comparator<PostingResponseDto> recent = Comparator.comparing(PostingResponseDto::getPostedAt).reversed();
        return switch (sort) {
            case RECENT -> recent;
            case DEADLINE -> Comparator.comparing((PostingResponseDto posting) ->
                    posting.getDeadline() == null ? NO_DEADLINE : posting.getDeadline()).thenComparing(recent);
            case FIT -> Comparator.comparing((PostingResponseDto posting) ->
                    posting.getFitScore() == null ? -1 : posting.getFitScore(), Comparator.reverseOrder()).thenComparing(recent);
        };
    }
}
