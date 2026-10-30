package dev.hidly.javadda.skill.data.repository;

import dev.hidly.javadda.skill.data.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRepository extends JpaRepository<Skill, String> {
}
