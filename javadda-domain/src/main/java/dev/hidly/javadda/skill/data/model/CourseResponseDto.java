package dev.hidly.javadda.skill.data.model;

import dev.hidly.javadda.skill.data.entity.Course;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 리포트 안에도 이 모양 그대로 저장해요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseResponseDto {
    private String id;
    private String title;
    private String provider;
    private String level;
    private Integer hours;
    private String url;

    public static CourseResponseDto from(Course course) {
        return CourseResponseDto.builder()
                .id(course.getId())
                .title(course.getTitle())
                .provider(course.getProvider())
                .level(course.getCourseLevel())
                .hours(course.getHours())
                .url(course.getUrl())
                .build();
    }
}
