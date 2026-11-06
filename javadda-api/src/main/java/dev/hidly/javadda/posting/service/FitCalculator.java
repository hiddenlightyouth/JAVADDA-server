package dev.hidly.javadda.posting.service;

import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.resume.data.model.ResumeSkillDto;
import dev.hidly.javadda.resume.data.entity.Resume;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 공고와 이력서의 적합도(0에서 100)예요. 필수 역량 60%, 우대 역량 25%, 역량 폭 15%이고,
 * 역량마다 숙련도 3을 채우면 1점이에요. 프론트엔드의 `fitOf`와 같은 규칙이에요.
 */
@Component
public class FitCalculator {
    public static final int ENOUGH_LEVEL = 3;

    /** 서류의 스킬 이름과 숙련도 표예요. 공고 여러 개와 비교할 때 한 번만 만들어요. */
    public Map<String, Integer> levelsOf(Resume resume) {
        Map<String, Integer> levels = new HashMap<>();
        for (ResumeSkillDto skill : resume.getSkills()) {
            levels.put(skill.getName(), skill.getLevel());
        }
        return levels;
    }

    /** 이력서에 역량이 없으면 null이에요. */
    public Integer fitOf(JobPosting posting, Resume resume) {
        return fitOf(posting, levelsOf(resume), resume.getSkills().size());
    }

    public Integer fitOf(JobPosting posting, Map<String, Integer> levels, int skillCount) {
        if (skillCount == 0) {
            return null;
        }
        double required = score(posting.getRequired(), levels);
        double preferred = score(posting.getPreferred(), levels);
        double breadth = Math.min(1, skillCount / 10.0);
        return (int) Math.round((required * 0.6 + preferred * 0.25 + breadth * 0.15) * 100);
    }

    private static double score(List<String> skills, Map<String, Integer> levels) {
        if (skills.isEmpty()) {
            return 1;
        }
        return skills.stream()
                .mapToDouble(skill -> Math.min(1, levels.getOrDefault(skill, 0) / (double) ENOUGH_LEVEL))
                .sum() / skills.size();
    }
}
