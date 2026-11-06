package dev.hidly.javadda.company.data.entity;

import dev.hidly.javadda.company.data.enums.CompanyCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "company")
public class Company {
    /** 고용24에서 공고와 함께 들어온 기업의 순서예요. 이보다 앞선 기업만 기업 버튼 줄에 나와요. */
    public static final int BOARD_ORDER = 1000;

    /** 프론트엔드의 로고 파일 이름(public/logos/아이디.png)과 같은 영문 아이디예요. */
    @Id
    @Column(length = 50)
    private String id;

    @Column(nullable = false)
    private String name;

    /** 로고가 없을 때 보여줄 머리글자 */
    @Column(nullable = false, length = 10)
    private String initial;

    private String logo;

    @Column(nullable = false)
    private String industry;

    @Column(nullable = false, length = 500)
    private String site;

    @Column(length = 500)
    private String techBlog;

    /** 사업 분류. 아직 분류하지 않았으면 비어 있어요. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CompanyCategory category;

    /** 기업 버튼 줄의 순서 */
    @Column(nullable = false)
    private Integer displayOrder;

    /** 기업 버튼 줄과 기업으로 둘러보기에 보여줄 기업이에요. */
    public boolean isFeatured() {
        return displayOrder != null && displayOrder < BOARD_ORDER;
    }
}
