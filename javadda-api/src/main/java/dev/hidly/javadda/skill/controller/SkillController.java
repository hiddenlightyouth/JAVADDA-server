package dev.hidly.javadda.skill.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.skill.data.dto.SkillResponseDto;
import dev.hidly.javadda.skill.service.SkillService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/skills")
@RequiredArgsConstructor
public class SkillController {
    private final SkillService skillService;

    @GetMapping
    @Operation(summary = "역량 이름 추천 (이름과 별칭으로 찾기)")
    public GlobalResponse<List<SkillResponseDto>> suggestSkills(@RequestParam String query,
                                                                @RequestParam(required = false) List<String> exclude,
                                                                @RequestParam(defaultValue = "8") int limit) {
        return skillService.suggestSkills(query, exclude, limit);
    }
}
