package dev.hidly.javadda.company.data.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    /** 기업 버튼 줄의 순서 */
    @Column(nullable = false)
    private Integer displayOrder;
}
