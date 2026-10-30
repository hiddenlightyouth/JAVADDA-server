package dev.hidly.javadda.skill.data.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashSet;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "skill")
public class Skill {
    /** 하나로 모은 표기(Spring Boot, 테스트 코드) */
    @Id
    @Column(length = 100)
    private String name;

    /** 레이더의 축(언어, 프레임워크, 데이터베이스, 인프라, 협업, CS 기초) */
    @Column(nullable = false, length = 30)
    private String axis;

    /** 같은 직군 공고 중 이 스킬을 적은 비율(0에서 1). 모르면 비워 둬요. */
    private Double marketShare;

    /** 지난 6개월 사이 요구의 변화(퍼센트 포인트) */
    private Integer marketChange;

    /** 같은 스킬의 다른 표기(스프링부트, springboot). 소문자로 저장해요. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "skill_alias", joinColumns = @JoinColumn(name = "skill_name"))
    @Column(name = "alias", nullable = false, length = 100)
    @Builder.Default
    private Set<String> aliases = new HashSet<>();
}
