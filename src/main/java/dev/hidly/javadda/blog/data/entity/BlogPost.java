package dev.hidly.javadda.blog.data.entity;

import dev.hidly.javadda.common.jpa.StringListConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "blog_post")
public class BlogPost {
    @Id
    @Column(length = 100)
    private String id;

    @Column(nullable = false, length = 500)
    private String title;

    /** 원문 주소 */
    @Column(nullable = false, length = 1000)
    private String url;

    @Column(nullable = false)
    private LocalDate publishedOn;

    /** 두 문장 안쪽의 요약 */
    @Column(nullable = false, length = 1000)
    private String summary;

    /** 글의 주제(ai-agent, infra 같은 아이디) */
    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> themes = new ArrayList<>();

    /** 글에 나온 기술 */
    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> skills = new ArrayList<>();
}
