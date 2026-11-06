package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.resume.data.model.ResumeSkillDto;
import dev.hidly.javadda.skill.service.SkillDictionary;
import dev.hidly.javadda.skill.service.SkillService;
import lombok.RequiredArgsConstructor;
import dev.hidly.javadda.common.text.ResultPattern;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 서류의 글자에서 역량과 문단을 규칙으로 읽어요. AI를 쓸 수 없을 때 ResumeAiAnalyzer가 대신 불러요.
 * 스킬 사전(이름과 별칭)으로 찾고, 몇 번 나왔는지와 그 문장에 한 일과 숫자가 있는지로 숙련도(1에서 5)를 어림해요. 같은 글자면 결과도 같아요.
 */
@Component
@RequiredArgsConstructor
public class ResumeAnalyzer {
    private static final int MAX_SKILLS = 30;
    private static final int MAX_PARAGRAPHS = 12;
    private static final int MIN_PARAGRAPH = 30;
    private static final int MAX_PARAGRAPH = 1000;
    private static final int MAX_EVIDENCE = 150;

    private static final Pattern ACTION = Pattern.compile(
            "(구현|개발|설계|도입|적용|개선|최적화|구축|운영|해결|전환|마이그레이션|리팩터링|자동화|줄였|높였|implemented|built|designed|improved|reduced)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?。])\\s+");
    private static final Pattern BLANK_LINE = Pattern.compile("\\n\\s*\\n");
    private static final Pattern LINE_END = Pattern.compile(".*([.!?。]|다|요)$");

    private final SkillService skillService;

    public record Analysis(List<ResumeSkillDto> skills, List<String> paragraphs) {
    }

    public Analysis analyze(String rawText) {
        String text = rawText == null ? "" : rawText.replace("\r", "").replace('\u00A0', ' ');
        // PDF는 문장 중간에서 줄이 바뀌어서, 문단으로 이어 붙인 뒤에 문장을 나눠요.
        List<String> blocks = splitBlocks(text);
        List<String> sentences = blocks.stream()
                .flatMap(SENTENCE_END::splitAsStream)
                .map(String::strip)
                .filter(sentence -> !sentence.isEmpty())
                .toList();
        List<String> paragraphs = blocks.stream()
                .filter(paragraph -> paragraph.length() >= MIN_PARAGRAPH)
                .map(paragraph -> paragraph.length() <= MAX_PARAGRAPH ? paragraph : paragraph.substring(0, MAX_PARAGRAPH))
                .limit(MAX_PARAGRAPHS)
                .toList();
        return new Analysis(extractSkills(sentences), paragraphs);
    }

    private List<ResumeSkillDto> extractSkills(List<String> sentences) {
        SkillDictionary dictionary = skillService.getDictionary();
        List<Found> found = new ArrayList<>();
        for (String skill : dictionary.names()) {
            Pattern pattern = dictionary.patternOf(skill);
            if (pattern == null) {
                continue;
            }
            int mentions = 0;
            List<String> hits = new ArrayList<>();
            for (String sentence : sentences) {
                Matcher matcher = pattern.matcher(sentence);
                int count = 0;
                while (matcher.find()) {
                    count++;
                }
                if (count > 0) {
                    mentions += count;
                    hits.add(sentence);
                }
            }
            if (mentions > 0) {
                found.add(new Found(skill, mentions, hits));
            }
        }
        return found.stream()
                .map(Found::toSkill)
                .sorted(Comparator.comparing(ResumeSkillDto::getLevel).reversed())
                .limit(MAX_SKILLS)
                .toList();
    }

    private record Found(String skill, int mentions, List<String> sentences) {
        ResumeSkillDto toSkill() {
            int level = mentions >= 8 ? 5 : mentions >= 5 ? 4 : mentions >= 3 ? 3 : mentions;
            boolean shown = sentences.stream().anyMatch(sentence -> ACTION.matcher(sentence).find() && ResultPattern.hasResult(sentence));
            if (shown) {
                level = Math.min(5, level + 1);
            }
            String evidence = sentences.stream()
                    .filter(sentence -> ACTION.matcher(sentence).find() && ResultPattern.hasResult(sentence))
                    .findFirst()
                    .or(() -> sentences.stream().filter(sentence -> ACTION.matcher(sentence).find()).findFirst())
                    .orElse(sentences.getFirst());
            return ResumeSkillDto.builder()
                    .name(skill)
                    .level(level)
                    .evidence(shorten(evidence))
                    .build();
        }
    }

    private static String shorten(String sentence) {
        return sentence.length() <= MAX_EVIDENCE ? sentence : sentence.substring(0, MAX_EVIDENCE - 3).strip() + "...";
    }

    /**
     * 문단을 나눠요. 빈 줄로 나뉘어 있으면 그대로 쓰고, PDF처럼 줄마다 끊겨 있으면 문장이 끝나는 줄에서 이어 붙여 문단을 만들어요.
     */
    private static List<String> splitBlocks(String text) {
        List<String> blocks = BLANK_LINE.splitAsStream(text).map(String::strip).filter(block -> !block.isEmpty()).toList();
        List<String> paragraphs = new ArrayList<>();
        if (blocks.size() >= 3) {
            blocks.forEach(block -> paragraphs.add(block.replaceAll("\\s+", " ")));
        } else {
            StringBuilder current = new StringBuilder();
            for (String rawLine : text.split("\\n")) {
                String line = rawLine.strip();
                if (line.isEmpty()) {
                    flush(current, paragraphs);
                    continue;
                }
                if (!current.isEmpty()) {
                    current.append(' ');
                }
                current.append(line);
                if (current.length() >= 80 && LINE_END.matcher(line).matches()) {
                    flush(current, paragraphs);
                }
            }
            flush(current, paragraphs);
        }
        return paragraphs;
    }

    private static void flush(StringBuilder current, List<String> paragraphs) {
        if (!current.isEmpty()) {
            paragraphs.add(current.toString().replaceAll("\\s+", " ").strip());
            current.setLength(0);
        }
    }
}
