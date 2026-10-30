package dev.hidly.javadda.skill.data.entity;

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
@Table(name = "course")
public class Course {
    @Id
    @Column(length = 50)
    private String id;

    /** 이 강의로 채우는 스킬 */
    @Column(nullable = false, length = 100)
    private String skill;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 50)
    private String provider;

    /** 입문, 초급, 중급 */
    @Column(nullable = false, length = 20)
    private String courseLevel;

    @Column(nullable = false)
    private Integer hours;

    @Column(nullable = false, length = 500)
    private String url;
}
