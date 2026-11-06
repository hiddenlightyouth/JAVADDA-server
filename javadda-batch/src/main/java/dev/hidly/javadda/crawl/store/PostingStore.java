package dev.hidly.javadda.crawl.store;

import dev.hidly.javadda.company.data.repository.CompanyRepository;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.enums.PostingOrigin;
import dev.hidly.javadda.posting.data.enums.PostingSource;
import dev.hidly.javadda.posting.data.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 모으기가 공고를 읽고 쓰는 곳이에요. 배치 앱은 API의 서비스 없이 리포지토리를 바로 써요. */
@Component
@RequiredArgsConstructor
public class PostingStore {
    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;

    /** 열려 있는 공고 전부예요. 블로그 총정리에서 공고가 많이 적은 역량을 셀 때 써요. */
    @Transactional(readOnly = true)
    public List<JobPosting> getAllPostingEntities() {
        return jobPostingRepository.findOpenWithCompany();
    }

    /** 채용 페이지에서 모은 공고를 저장해요. 같은 아이디가 있으면 내용을 새로 바꾸고 다시 열어요. */
    @Transactional
    public void saveCrawledPosting(JobPosting posting, String companyId) {
        posting.setCompany(companyRepository.getReferenceById(companyId));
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
}
