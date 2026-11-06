package dev.hidly.javadda.contest.data.entity;

import dev.hidly.javadda.common.jpa.StringListConverter;
import dev.hidly.javadda.contest.data.converter.ContestLinkListConverter;
import dev.hidly.javadda.contest.data.model.ContestLinkDto;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 공모전 사이트(링커리어, 캠퍼스픽, 위비티, 씽굿)에서 모은 공모전이에요.
 * 같은 공모전이 여러 사이트에 올라오면 제목을 다듬은 값(아이디)으로 한 줄에 합치고, 사이트마다 주소를 links에 더해요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "contest")
public class Contest {
    /** c- + 다듬은 제목의 해시 */
    @Id
    @Column(length = 40)
    private String id;

    @Column(nullable = false, length = 500)
    private String title;

    /** 주최 */
    @Column(length = 300)
    private String organizer;

    /** ContestCategory의 아이디(it, idea 등) */
    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> categories = new ArrayList<>();

    /** 접수 시작. 모르면 null */
    private LocalDate startDate;

    /** 접수 마감. 모르면 null */
    private LocalDate deadline;

    @Column(length = 1000)
    private String imageUrl;

    /** 상금(1등이나 전체, 사이트가 적은 그대로) */
    @Column(length = 200)
    private String prize;

    @Convert(converter = ContestLinkListConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<ContestLinkDto> links = new ArrayList<>();

    /** 처음 모은 때 */
    @Column(nullable = false)
    private LocalDateTime firstSeenAt;

    /** 마지막으로 어느 사이트에서든 다시 본 때 */
    @Column(nullable = false)
    private LocalDateTime lastSeenAt;
}
