package dev.hidly.javadda.blog.service;

import dev.hidly.javadda.blog.data.dto.BlogDigestResponseDto;
import dev.hidly.javadda.blog.data.dto.BlogOutlookResponseDto;
import dev.hidly.javadda.blog.data.entity.BlogOutlook;
import dev.hidly.javadda.blog.data.entity.BlogPost;
import dev.hidly.javadda.blog.data.repository.BlogDigestRepository;
import dev.hidly.javadda.blog.data.repository.BlogOutlookRepository;
import dev.hidly.javadda.common.response.GlobalResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BlogService {
    private final BlogDigestRepository blogDigestRepository;
    private final BlogOutlookRepository blogOutlookRepository;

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

    /** 기업 기술 블로그의 최근 글 제목이에요(최신부터). 서류 검증과 예상 질문에 써요. */
    @Transactional(readOnly = true)
    public List<String> findLatestPostTitles(String companyId, int limit) {
        return blogDigestRepository.findById(companyId)
                .map(digest -> digest.getPosts().stream().limit(limit).map(BlogPost::getTitle).toList())
                .orElse(List.of());
    }
}
