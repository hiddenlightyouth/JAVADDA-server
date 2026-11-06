package dev.hidly.javadda.blog.data.entity;

import dev.hidly.javadda.blog.data.converter.BlogConcernListConverter;
import dev.hidly.javadda.blog.data.model.BlogConcernDto;
import dev.hidly.javadda.common.jpa.StringListConverter;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/** 기업 하나의 기술 블로그 요약이에요. 대표 글과 요즘 고민 분석, 면접에서 쓸 점을 담아요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "blog_digest")
public class BlogDigest {
    @Id
    @Column(length = 50)
    private String companyId;

    /** 블로그 주소 */
    @Column(nullable = false, length = 500)
    private String blog;

    /** 블로그를 어디서 운영하는지(사내 블로그, 미디엄) */
    @Column(nullable = false, length = 100)
    private String platform;

    /** 요즘 가장 큰 고민 한 줄 */
    @Column(nullable = false, length = 500)
    private String headline;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String analysis;

    @Convert(converter = BlogConcernListConverter.class)
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    @Builder.Default
    private List<BlogConcernDto> concerns = new ArrayList<>();

    /** 면접과 서류에서 쓸 점 */
    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> interview = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "company_id", nullable = false)
    @OrderBy("publishedOn DESC, id ASC")
    @Builder.Default
    private List<BlogPost> posts = new ArrayList<>();

    /** 기업 버튼 줄과 같은 순서 */
    @Column(nullable = false)
    private Integer displayOrder;
}
