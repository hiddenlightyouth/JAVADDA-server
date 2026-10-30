package dev.hidly.javadda.plan.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.plan.data.entity.SkillPlan;
import dev.hidly.javadda.plan.data.repository.SkillPlanRepository;
import dev.hidly.javadda.skill.service.SkillService;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PlanService {
    private final SkillPlanRepository skillPlanRepository;
    private final AuthService authService;
    private final SkillService skillService;

    private List<String> plansOf(User user) {
        return skillPlanRepository.findAllByUserOrderByCreatedAtAscIdAsc(user).stream()
                .map(SkillPlan::getSkill)
                .toList();
    }

    @Transactional(readOnly = true)
    public GlobalResponse<List<String>> getPlans(String email) {
        return GlobalResponse.ok(plansOf(authService.getUserEntity(email)));
    }

    /** 보완 계획에 넣어요. 이미 있으면 그대로 둬요. 바뀐 뒤의 목록을 돌려줘요. */
    @Transactional
    public GlobalResponse<List<String>> addPlan(String email, String skill) {
        User user = authService.getUserEntity(email);
        String name = skillService.getDictionary().canonical(skill);
        if (skillPlanRepository.findByUserAndSkill(user, name).isEmpty()) {
            skillPlanRepository.save(SkillPlan.builder()
                    .user(user)
                    .skill(name)
                    .createdAt(LocalDateTime.now())
                    .build());
        }
        return GlobalResponse.ok(plansOf(user));
    }

    @Transactional
    public GlobalResponse<List<String>> removePlan(String email, String skill) {
        User user = authService.getUserEntity(email);
        String name = skillService.getDictionary().canonical(skill);
        skillPlanRepository.findByUserAndSkill(user, name).ifPresent(skillPlanRepository::delete);
        skillPlanRepository.flush();
        return GlobalResponse.ok(plansOf(user));
    }
}
