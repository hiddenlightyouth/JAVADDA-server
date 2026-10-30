package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.text.PiiMasker;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.resume.data.dto.ResumeSkillDto;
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
 * 서류를 AI로 읽어 역량(이름, 숙련도, 근거)과 문단을 뽑아요. 개인정보는 가리고 보내요.
 * 근거 문장이 원문에 없으면(AI가 지어냈으면) 근거를 비우고 숙련도를 2까지 낮춰요.
 * AI를 쓸 수 없거나 실패하면 스킬 사전으로 읽어요(ResumeAnalyzer).
 */
@Component
@RequiredArgsConstructor
public class ResumeAiAnalyzer {
    public static final String RULES = "rules";
    private static final int MAX_INPUT = 30_000;
    private static final int MAX_SKILLS = 40;
    private static final int MAX_PARAGRAPHS = 12;
    private static final int MIN_PARAGRAPH = 30;
    private static final int MAX_PARAGRAPH = 1000;
    private static final int MAX_EVIDENCE = 200;
    private static final int UNPROVEN_LEVEL = 2;

    private final AiService aiService;
    private final SkillService skillService;
    private final ResumeAnalyzer ruleAnalyzer;

    public record Result(List<ResumeSkillDto> skills, List<String> paragraphs, String analyzedBy) {
    }

    record AiSkill(String name, int level, String evidence) {
    }

    record AiResume(List<AiSkill> skills, List<String> paragraphs) {
    }

    record Input(String documentName, String source, List<String> knownSkills, String text) {
    }

    public Result analyze(String rawText, String documentName, String source, Optional<AiService.AiModel> model, Progress progress) {
        String masked = PiiMasker.mask(rawText);
        String text = masked.length() <= MAX_INPUT ? masked : masked.substring(0, MAX_INPUT);
        SkillDictionary dictionary = skillService.getDictionary();

        // 답은 서류 문단을 옮긴 것과 역량 목록이라, 원문 길이로 답의 길이를 어림해요.
        int expectedChars = Math.min(text.length(), 12_000) + 2_500;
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

        List<String> paragraphs = reply.get().paragraphs() == null ? List.of() : reply.get().paragraphs().stream()
                .filter(paragraph -> paragraph != null && paragraph.strip().length() >= MIN_PARAGRAPH)
                .map(paragraph -> paragraph.strip().length() <= MAX_PARAGRAPH ? paragraph.strip() : paragraph.strip().substring(0, MAX_PARAGRAPH))
                .limit(MAX_PARAGRAPHS)
                .toList();
        if (paragraphs.isEmpty()) {
            paragraphs = ruleAnalyzer.analyze(masked).paragraphs();
        }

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
