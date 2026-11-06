package dev.hidly.javadda.blog.service;

import dev.hidly.javadda.blog.data.model.BlogConcernDto;
import dev.hidly.javadda.blog.data.dto.BlogDigestResponseDto;
import dev.hidly.javadda.blog.data.dto.BlogOutlookResponseDto;
import dev.hidly.javadda.blog.data.entity.BlogDigest;
import dev.hidly.javadda.blog.data.entity.BlogOutlook;
import dev.hidly.javadda.blog.data.entity.BlogPost;
import dev.hidly.javadda.blog.data.repository.BlogDigestRepository;
import dev.hidly.javadda.blog.data.repository.BlogOutlookRepository;
import dev.hidly.javadda.common.response.GlobalResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BlogService {
    private final BlogDigestRepository blogDigestRepository;
    private final BlogOutlookRepository blogOutlookRepository;

    /** 총정리를 쓸 때 읽는 글 하나예요. 기업 아이디를 붙여 여러 기업의 글을 한 목록에 섞어요. */
    public record CompanyPost(String companyId, String title, LocalDate date, String summary, List<String> themes, List<String> skills) {
    }

    @Transactional(readOnly = true)
    public GlobalResponse<List<BlogDigestResponseDto>> getBlogDigests() {
        return GlobalResponse.ok(
                blogDigestRepository.findAllByOrderByDisplayOrderAsc().stream()
                        .filter(digest -> !digest.getPosts().isEmpty())
                        .map(BlogDigestResponseDto::from)
                        .toList()
        );
    }

    /** 모든 블로그를 묶은 총정리예요. 아직 AI가 쓰지 않았으면 data가 null이고, 화면이 글에서 계산해요. */
    @Transactional(readOnly = true)
    public GlobalResponse<BlogOutlookResponseDto> getOutlook() {
        return GlobalResponse.ok(blogOutlookRepository.findById(BlogOutlook.SINGLE_ID).map(BlogOutlookResponseDto::from).orElse(null));
    }

    /** 총정리를 마지막으로 쓴 때예요. 없으면 비어 있어요. */
    @Transactional(readOnly = true)
    public Optional<LocalDateTime> findOutlookGeneratedAt() {
        return blogOutlookRepository.findById(BlogOutlook.SINGLE_ID).map(BlogOutlook::getGeneratedAt);
    }

    /** AI가 쓴 총정리를 하나뿐인 줄에 덮어써요. */
    @Transactional
    public void saveOutlook(BlogOutlook outlook) {
        outlook.setId(BlogOutlook.SINGLE_ID);
        blogOutlookRepository.save(outlook);
    }

    /** since부터 올라온 모든 기업의 글이에요(최신부터). 총정리를 쓸 때 읽어요. */
    @Transactional(readOnly = true)
    public List<CompanyPost> findPostsSince(LocalDate since) {
        return blogDigestRepository.findAllByOrderByDisplayOrderAsc().stream()
                .flatMap(digest -> digest.getPosts().stream()
                        .filter(post -> !post.getPublishedOn().isBefore(since))
                        .map(post -> new CompanyPost(digest.getCompanyId(), post.getTitle(), post.getPublishedOn(), post.getSummary(),
                                List.copyOf(post.getThemes()), List.copyOf(post.getSkills()))))
                .sorted(Comparator.comparing(CompanyPost::date).reversed())
                .toList();
    }

    /** 기업 기술 블로그의 최근 글 제목이에요(최신부터). 서류 검증과 예상 질문에 써요. */
    @Transactional(readOnly = true)
    public List<String> findLatestPostTitles(String companyId, int limit) {
        return blogDigestRepository.findById(companyId)
                .map(digest -> digest.getPosts().stream().limit(limit).map(BlogPost::getTitle).toList())
                .orElse(List.of());
    }

    // ---------- 블로그 모으기(crawl)가 쓰는 곳 ----------

    /** 이미 담아 둔 글의 원문 주소예요. 새 글만 골라 요약해요. */
    @Transactional(readOnly = true)
    public Set<String> findPostUrls(String companyId) {
        return blogDigestRepository.findById(companyId)
                .map(digest -> digest.getPosts().stream().map(BlogPost::getUrl).collect(Collectors.toSet()))
                .orElse(Set.of());
    }

    /** 최근 글이에요(최신부터). 요즘 고민 분석을 다시 쓸 때 써요. */
    @Transactional(readOnly = true)
    public List<BlogPost> findRecentPosts(String companyId, int limit) {
        return blogDigestRepository.findById(companyId)
                .map(digest -> digest.getPosts().stream()
                        .sorted(Comparator.comparing(BlogPost::getPublishedOn).reversed())
                        .limit(limit)
                        .map(post -> BlogPost.builder()
                                .id(post.getId())
                                .title(post.getTitle())
                                .url(post.getUrl())
                                .publishedOn(post.getPublishedOn())
                                .summary(post.getSummary())
                                .themes(new ArrayList<>(post.getThemes()))
                                .skills(new ArrayList<>(post.getSkills()))
                                .build())
                        .toList())
                .orElse(List.of());
    }

    /** 새 글을 더해요. 그 기업의 블로그 요약이 없으면 새로 만들어요. 더한 글 수를 돌려줘요. */
    @Transactional
    public int addPosts(String companyId, String blogUrl, String platform, int displayOrder, List<BlogPost> posts) {
        BlogDigest digest = blogDigestRepository.findById(companyId).orElseGet(() -> BlogDigest.builder()
                .companyId(companyId)
                .blog(blogUrl)
                .platform(platform == null ? "" : platform)
                .headline("")
                .analysis("")
                .displayOrder(displayOrder)
                .build());
        Set<String> known = digest.getPosts().stream().map(BlogPost::getUrl).collect(Collectors.toSet());
        Set<String> knownIds = digest.getPosts().stream().map(BlogPost::getId).collect(Collectors.toSet());
        int added = 0;
        for (BlogPost post : posts) {
            if (known.add(post.getUrl()) && knownIds.add(post.getId())) {
                digest.getPosts().add(post);
                added++;
            }
        }
        blogDigestRepository.save(digest);
        return added;
    }

    /** AI가 다시 쓴 요즘 고민 분석을 저장해요. */
    @Transactional
    public void updateAnalysis(String companyId, String headline, String analysis, List<BlogConcernDto> concerns, List<String> interview) {
        blogDigestRepository.findById(companyId).ifPresent(digest -> {
            digest.setHeadline(headline);
            digest.setAnalysis(analysis);
            digest.setConcerns(new ArrayList<>(concerns));
            digest.setInterview(new ArrayList<>(interview));
        });
    }
}
