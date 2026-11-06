package dev.hidly.javadda.skill.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.skill.data.dto.SkillResponseDto;
import dev.hidly.javadda.skill.data.repository.CourseRepository;
import dev.hidly.javadda.skill.data.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SkillService {
    private static final int MAX_SUGGESTIONS = 20;

    private final SkillRepository skillRepository;
    private final CourseRepository courseRepository;

    private volatile SkillDictionary dictionary;

    /** 스킬 표를 처음 쓸 때 한 번 읽어 둬요. 스킬이나 강의를 바꾸면 refresh를 불러요. */
    public SkillDictionary getDictionary() {
        SkillDictionary current = dictionary;
        if (current == null) {
            current = new SkillDictionary(skillRepository.findAll(), courseRepository.findAll());
            dictionary = current;
        }
        return current;
    }

    public void refresh() {
        dictionary = null;
    }

    public GlobalResponse<List<SkillResponseDto>> suggestSkills(String query, List<String> exclude, int limit) {
        SkillDictionary skills = getDictionary();
        Set<String> excluded = new HashSet<>();
        if (exclude != null) {
            exclude.forEach(name -> excluded.add(skills.canonical(name)));
        }
        int size = Math.clamp(limit, 1, MAX_SUGGESTIONS);

        return GlobalResponse.ok(
                skills.suggest(query, excluded, size).stream()
                        .map(name -> SkillResponseDto.builder()
                                .name(name)
                                .axis(skills.axisOf(name))
                                .build())
                        .toList()
        );
    }
}
