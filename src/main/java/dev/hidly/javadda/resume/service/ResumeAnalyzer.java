package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.resume.data.dto.ResumeSkillDto;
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
    private static final int MAX_PARAGRAPHS = 16;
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

    /** 이력서의 제목 줄이에요(교육, 활동, 프로젝트 등). 이 줄에서 새 문단을 시작해요. */
    private static final Pattern HEADING = Pattern.compile(
            "^(자기\\s*소개|소개|경력|경험|주요\\s*프로젝트|프로젝트|기술\\s*스택|기술|스킬|교육|학력|활동|대외\\s*활동|수상|수상\\s*경력|자격증?|어학|연락처"
                    + "|about|summary|projects?|experience|work experience|education|skills?|tech stack|awards?|activities|certifications?)\\s*:?$",
            Pattern.CASE_INSENSITIVE);
    /** 기간이 적힌 줄이에요(2025.12 ~ 2026.02, 2024.03 - 현재). 새 프로젝트나 경력이 시작되는 줄이라 그 앞에서 끊어요. */
    private static final Pattern PERIOD = Pattern.compile(".*\\d{4}\\s*[.\\-/]\\s*\\d{1,2}\\s*[~\\-–]\\s*(\\d{4}|현재|재직|진행).*");
    private static final int MAX_HEADING = 20;

    /**
     * 문단을 나눠요. 빈 줄로 나뉘어 있으면 빈 줄에서, PDF처럼 줄마다 끊겨 있으면 문장이 끝나는 줄에서 이어 붙여 문단을 만들어요.
     * 어느 쪽이든 제목 줄(교육, 활동 등)과 기간이 적힌 줄에서는 새 문단을 시작해요. 연락처와 소개, 학력과 활동이 한 문단에 섞이지 않게요.
     * 제목은 새 문단의 맨 앞에 붙여 어떤 내용인지 남겨요.
     */
    static List<String> splitBlocks(String text) {
        boolean byBlankLine = BLANK_LINE.splitAsStream(text).map(String::strip).filter(block -> !block.isEmpty()).count() >= 3;
        List<String> paragraphs = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        String heading = "";
        for (String rawLine : text.split("\\n")) {
            String line = rawLine.strip();
            if (line.isEmpty()) {
                flush(current, paragraphs);
                continue;
            }
            if (line.length() <= MAX_HEADING && HEADING.matcher(line).matches()) {
                flush(current, paragraphs);
                heading = line.replaceAll(":$", "").strip();
                current.append(heading);
                continue;
            }
            // 제목만 담긴 문단이 아니면 기간 줄 앞에서 끊어요.
            if (PERIOD.matcher(line).matches() && current.length() > heading.length()) {
                flush(current, paragraphs);
            }
            // 같은 제목 아래에서 새로 시작하는 문단에는 제목을 다시 붙여요.
            if (current.isEmpty()) {
                current.append(heading);
            }
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(line);
            if (!byBlankLine && current.length() >= 80 && LINE_END.matcher(line).matches()) {
                flush(current, paragraphs);
            }
        }
        flush(current, paragraphs);
        return paragraphs;
    }

    private static void flush(StringBuilder current, List<String> paragraphs) {
        if (!current.isEmpty()) {
            paragraphs.add(current.toString().replaceAll("\\s+", " ").strip());
            current.setLength(0);
        }
    }
}
