package dev.hidly.javadda.posting.data.entity;

import dev.hidly.javadda.common.jpa.StringListConverter;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.posting.data.enums.PostingOrigin;
import dev.hidly.javadda.posting.data.enums.PostingSource;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "job_posting")
public class JobPosting {
    @Id
    @Column(length = 100)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JobFamily family;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CareerLevel career;

    @Column(nullable = false, length = 100)
    private String location;

    /** 처음 본 날 */
    @Column(nullable = false)
    private LocalDateTime postedAt;

    /** 마감일. 없으면 상시 채용이에요. */
    private LocalDateTime deadline;

    /** 필수 역량. 하나로 모은 표기로 저장해요. */
    @Convert(converter = StringListConverter.class)
    @Column(name = "required_skills", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> required = new ArrayList<>();

    /** 우대 역량 */
    @Convert(converter = StringListConverter.class)
    @Column(name = "preferred_skills", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> preferred = new ArrayList<>();

    @Column(nullable = false, length = 1000)
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostingSource source;

    @Column(nullable = false, length = 1000)
    private String url;

    /** 비어 있으면 예전에 넣은 보기 공고(SEED)예요. */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private PostingOrigin origin;

    /** 채용 페이지에서 내려갔거나, 실제 공고가 모여 보기 공고를 내린 때예요. 닫힌 공고는 목록에 나오지 않지만 리포트는 그대로 열려요. */
    private LocalDateTime closedAt;
}
