package dev.hidly.javadda.plan.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.plan.service.PlanService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/plans")
@RequiredArgsConstructor
public class PlanController {
    private final PlanService planService;

    @GetMapping
    @Operation(summary = "보완 계획에 넣은 스킬 목록 조회")
    public GlobalResponse<List<String>> getPlans() {
        return planService.getPlans(SecurityUtil.getUsername());
    }

    @PutMapping("/{skill}")
    @Operation(summary = "보완 계획에 스킬 넣기")
    public GlobalResponse<List<String>> addPlan(@PathVariable String skill) {
        return planService.addPlan(SecurityUtil.getUsername(), skill);
    }

    @DeleteMapping("/{skill}")
    @Operation(summary = "보완 계획에서 스킬 빼기")
    public GlobalResponse<List<String>> removePlan(@PathVariable String skill) {
        return planService.removePlan(SecurityUtil.getUsername(), skill);
    }
}
