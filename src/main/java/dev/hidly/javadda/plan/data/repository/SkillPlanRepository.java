package dev.hidly.javadda.plan.data.repository;

import dev.hidly.javadda.plan.data.entity.SkillPlan;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SkillPlanRepository extends JpaRepository<SkillPlan, Long> {
    List<SkillPlan> findAllByUserOrderByCreatedAtAscIdAsc(User user);

    Optional<SkillPlan> findByUserAndSkill(User user, String skill);
}
