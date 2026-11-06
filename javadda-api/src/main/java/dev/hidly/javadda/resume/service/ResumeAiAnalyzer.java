package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.text.PiiMasker;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.resume.data.model.ResumeSkillDto;
import dev.hidly.javadda.skill.service.SkillDictionary;
import dev.hidly.javadda.skill.service.SkillService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 서류를 AI로 읽어 역량(이름, 숙련도, 근거)을 뽑고, 문단은 규칙으로 나눠요. 개인정보는 가리고 보내요.
 * 근거 문장이 원문에 없으면(AI가 지어냈으면) 근거를 비우고 숙련도를 2까지 낮춰요.
 * AI를 쓸 수 없거나 실패하면 스킬 사전으로 읽어요(ResumeAnalyzer).
 */
@Component
@RequiredArgsConstructor
public class ResumeAiAnalyzer {
    public static final String RULES = "rules";
    private static final int MAX_INPUT = 30_000;
    private static final int MAX_SKILLS = 40;
    private static final int MAX_EVIDENCE = 200;
    private static final int UNPROVEN_LEVEL = 2;

    private final AiService aiService;
    private final SkillService skillService;
    private final ResumeAnalyzer ruleAnalyzer;

    public record Result(List<ResumeSkillDto> skills, List<String> paragraphs, String analyzedBy) {
    }

    record AiSkill(String name, int level, String evidence) {
    }

    record AiResume(List<AiSkill> skills) {
    }

    record Input(String documentName, String source, List<String> knownSkills, String text) {
    }

    public Result analyze(String rawText, String documentName, String source, Optional<AiService.AiModel> model, Progress progress) {
        String masked = PiiMasker.mask(rawText);
        String text = masked.length() <= MAX_INPUT ? masked : masked.substring(0, MAX_INPUT);
        SkillDictionary dictionary = skillService.getDictionary();

        // 답은 역량 목록뿐이라(문단은 서버가 나눠요) 짧아요. 역량 스무 개 남짓, 하나에 근거 한 문장이에요.
        int expectedChars = 2_600;
        Optional<AiResume> reply = aiService.generate(model, "resume",
                new Input(documentName, source, dictionary.names(), text), AiResume.class, 8000, progress, expectedChars);
        if (reply.isEmpty() || reply.get().skills() == null) {
            ResumeAnalyzer.Analysis rules = ruleAnalyzer.analyze(masked);
            return new Result(rules.skills(), rules.paragraphs(), RULES);
        }

        String haystack = normalize(text);
        Map<String, ResumeSkillDto> skills = new LinkedHashMap<>();
        for (AiSkill skill : reply.get().skills()) {
            if (skill == null || skill.name() == null || skill.name().isBlank()) {
                continue;
            }
            String name = dictionary.canonical(skill.name());
            String evidence = skill.evidence() == null ? "" : skill.evidence().strip();
            boolean proven = !evidence.isEmpty() && haystack.contains(normalize(evidence));
            int level = Math.clamp(skill.level(), 1, 5);
            if (!proven) {
                evidence = "";
                level = Math.min(level, UNPROVEN_LEVEL);
            }
            ResumeSkillDto candidate = ResumeSkillDto.builder()
                    .name(name.length() <= 100 ? name : name.substring(0, 100))
                    .level(level)
                    .evidence(evidence.length() <= MAX_EVIDENCE ? evidence : evidence.substring(0, MAX_EVIDENCE - 3) + "...")
                    .build();
            skills.merge(candidate.getName(), candidate, (a, b) -> a.getLevel() >= b.getLevel() ? a : b);
        }

        // 문단은 AI가 원문을 다시 옮겨 쓰면 답이 몇 배로 길어져서(느려요), 서버가 규칙으로 나눠요.
        List<String> paragraphs = ruleAnalyzer.analyze(masked).paragraphs();

        return new Result(
                skills.values().stream()
                        .sorted(Comparator.comparing(ResumeSkillDto::getLevel).reversed())
                        .limit(MAX_SKILLS)
                        .toList(),
                paragraphs,
                model.map(AiService.AiModel::id).orElse(RULES));
    }

    /** 띄어쓰기와 줄바꿈을 지워서 비교해요. PDF는 줄 끝에서 낱말이 갈라져 있어서요. */
    private static String normalize(String text) {
        return text.replaceAll("\\s+", "").toLowerCase();
    }
}
