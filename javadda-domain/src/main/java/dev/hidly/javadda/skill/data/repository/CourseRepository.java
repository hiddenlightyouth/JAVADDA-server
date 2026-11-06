package dev.hidly.javadda.skill.data.repository;

import dev.hidly.javadda.skill.data.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, String> {
}
