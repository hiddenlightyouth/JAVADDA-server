package dev.hidly.javadda.report.service;

import dev.hidly.javadda.common.text.SeededRandom;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.service.FitCalculator;
import dev.hidly.javadda.report.data.model.ExpectedQuestionDto;
import dev.hidly.javadda.report.data.model.RadarAxisDto;
import dev.hidly.javadda.report.data.model.RequirementCheckDto;
import dev.hidly.javadda.report.data.model.ScoreItemDto;
import dev.hidly.javadda.report.data.model.SkillGapDto;
import dev.hidly.javadda.report.data.model.SkillTrendDto;
import dev.hidly.javadda.report.data.enums.CheckStatus;
import dev.hidly.javadda.report.data.enums.GapKind;
import dev.hidly.javadda.report.data.enums.Requirement;
import dev.hidly.javadda.report.data.enums.ScoreKey;
import dev.hidly.javadda.resume.data.model.ResumeSkillDto;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.skill.data.model.CourseResponseDto;
import dev.hidly.javadda.skill.service.SkillDictionary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static dev.hidly.javadda.common.text.Josa.eulReul;
import static dev.hidly.javadda.common.text.Josa.eunNeun;
import static dev.hidly.javadda.common.text.Josa.iGa;

/**
 * 리포트의 값을 계산해요. 프론트엔드 `gap.ts`의 목 계산(buildGaps, buildRadar, buildTrends, buildBreakdown,
 * buildChecks, buildSummary)과 같은 규칙이고, 조사는 낱말 끝소리에 맞춰 붙여요.
 */
@Component
@RequiredArgsConstructor
public class ReportCalculator {
    private static final int LEVEL_MAX = 5;
    private static final int TREND_WEEKS = 12;
    private static final int TREND_SKILLS = 6;
    private static final int RISING_CHANGE = 5;

    private final FitCalculator fitCalculator;

    public record Result(int fitScore, String summary, List<ScoreItemDto> breakdown, List<RadarAxisDto> radar,
                         List<SkillGapDto> gaps, List<SkillTrendDto> trends, List<RequirementCheckDto> checks,
                         List<CourseResponseDto> courses, List<String> alternatives) {
    }

    public Result calculate(JobPosting posting, Resume resume, List<JobPosting> allPostings, SkillDictionary skills, String seed) {
        Map<String, Integer> levels = fitCalculator.levelsOf(resume);
        Map<String, String> evidence = new LinkedHashMap<>();
        for (ResumeSkillDto skill : resume.getSkills()) {
            evidence.put(skill.getName(), skill.getEvidence());
        }
        int skillCount = resume.getSkills().size();
        int fit = Objects.requireNonNullElse(fitCalculator.fitOf(posting, levels, skillCount), 0);
        List<SkillGapDto> gaps = buildGaps(posting, levels, evidence, skills);

        List<CourseResponseDto> courses = gaps.stream()
                .filter(gap -> gap.getKind() != GapKind.STRENGTH)
                .flatMap(gap -> gap.getCourses().stream())
                .collect(LinkedHashMap<String, CourseResponseDto>::new, (map, course) -> map.putIfAbsent(course.getId(), course), Map::putAll)
                .values().stream()
                .limit(4)
                .toList();

        List<String> alternatives = allPostings.stream()
                .filter(item -> !item.getId().equals(posting.getId()) && item.getFamily() == posting.getFamily())
                .map(item -> Map.entry(item.getId(), Objects.requireNonNullElse(fitCalculator.fitOf(item, levels, skillCount), 0)))
                .filter(entry -> entry.getValue() > fit)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(3)
                .map(Map.Entry::getKey)
                .toList();

        return new Result(
                fit,
                buildSummary(posting, fit, gaps),
                buildBreakdown(posting, resume, levels, skills),
                buildRadar(posting, resume, skills),
                gaps,
                buildTrends(posting, skills, seed),
                buildChecks(posting, levels),
                courses,
                alternatives
        );
    }

    private static GapKind kindOf(int level) {
        return level >= FitCalculator.ENOUGH_LEVEL ? GapKind.STRENGTH : level > 0 ? GapKind.PARTIAL : GapKind.MISSING;
    }

    private static List<SkillGapDto> buildGaps(JobPosting posting, Map<String, Integer> levels, Map<String, String> evidence,
                                               SkillDictionary skills) {
        List<SkillGapDto> gaps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String skill : posting.getRequired()) {
            if (seen.add(skill)) {
                gaps.add(gapOf(skill, Requirement.REQUIRED, levels.getOrDefault(skill, 0), evidence.get(skill), skills));
            }
        }
        for (String skill : posting.getPreferred()) {
            if (seen.add(skill)) {
                gaps.add(gapOf(skill, Requirement.PREFERRED, levels.getOrDefault(skill, 0), evidence.get(skill), skills));
            }
        }
        gaps.sort(Comparator.comparingInt((SkillGapDto gap) -> gap.getKind().ordinal())
                .thenComparing((a, b) -> a.getRequirement() == b.getRequirement()
                        ? Double.compare(b.getShare(), a.getShare())
                        : a.getRequirement() == Requirement.REQUIRED ? -1 : 1));
        return gaps;
    }

    private static SkillGapDto gapOf(String skill, Requirement requirement, int level, String evidence, SkillDictionary skills) {
        GapKind kind = kindOf(level);
        double share = skills.shareOf(skill);
        boolean strength = kind == GapKind.STRENGTH;
        boolean missing = kind == GapKind.MISSING;
        String found = evidence == null || evidence.isBlank() ? "" : " 서류에는 \"" + evidence + "\"라고 적혀 있어요.";
        int gain = requirement == Requirement.REQUIRED ? (missing ? 9 : 5) : (missing ? 4 : 2);

        String reason = switch (kind) {
            case STRENGTH -> "서류에서 " + eulReul(skill) + " 실제로 쓴 근거가 보여요." + found;
            case PARTIAL -> "서류에 " + iGa(skill) + " 보이지만 깊이를 보여주는 근거가 약해요." + found;
            case MISSING -> "서류 어디에도 " + eulReul(skill) + " 다룬 흔적이 없어요. 이 공고는 "
                    + (requirement == Requirement.REQUIRED ? "필수" : "우대") + " 역량으로 적고 있어요.";
        };

        return SkillGapDto.builder()
                .skill(skill)
                .kind(kind)
                .requirement(requirement)
                .share(share)
                .marketChange(skills.changeOf(skill))
                .reason(reason)
                .evidence(missing ? null : evidence)
                .actionPlan(strength ? List.of() : List.of(
                        skill + "의 핵심 개념을 정리하고 작은 예제로 손에 익혀요.",
                        "기존 프로젝트에 " + eulReul(skill) + " 적용해 보고, 왜 썼는지와 결과를 README에 남겨요.",
                        "면접에서 설명할 수 있게 겪은 문제와 해결 과정을 한 문단으로 적어 둬요."))
                .estimatedWeeks(missing ? (share > 0.5 ? 4 : 3) : 2)
                .scoreGain(strength ? 0 : gain)
                .courses(strength ? List.of() : skills.coursesFor(skill).stream().limit(2).toList())
                .appealPoints(strength ? List.of(
                        eulReul(skill) + " 쓴 프로젝트에서 맡은 역할과 결정 이유를 숫자와 함께 말해요.",
                        eulReul(skill) + " 쓰다 겪은 문제 하나를 골라 원인과 해결을 구조적으로 설명해요.") : List.of())
                .caution(strength ? skill + "의 내부 동작을 물어보면 깊이가 드러나요. 자주 쓰는 기능의 원리까지 한 번 짚어 두세요." : null)
                .expectedQuestions(List.of(
                        ExpectedQuestionDto.builder()
                                .question(eulReul(skill) + " 선택한 이유와 대안으로 고려한 것은 무엇이었나요?")
                                .points(List.of("문제 상황을 먼저 말해요", "비교한 대안과 기준을 들어요", "결과를 숫자로 보여줘요"))
                                .build(),
                        ExpectedQuestionDto.builder()
                                .question(eulReul(skill) + " 쓰면서 겪은 가장 어려운 문제는 무엇이었나요?")
                                .points(List.of("원인을 어떻게 찾았는지 과정을 말해요", "해결 뒤에 남긴 재발 방지 장치를 말해요"))
                                .build()))
                .build();
    }

    private static List<RadarAxisDto> buildRadar(JobPosting posting, Resume resume, SkillDictionary skills) {
        List<String> wantedAll = Stream.concat(posting.getRequired().stream(), posting.getPreferred().stream()).toList();
        return SkillDictionary.AXES.stream().map(axis -> {
            long wanted = wantedAll.stream().filter(skill -> skills.axisOf(skill).equals(axis)).count();
            List<ResumeSkillDto> mine = resume.getSkills().stream().filter(skill -> skills.axisOf(skill.getName()).equals(axis)).toList();
            double required = wanted == 0 ? 1 : Math.min(LEVEL_MAX, 2 + wanted);
            double level = mine.isEmpty() ? 0 : Math.min(LEVEL_MAX,
                    mine.stream().mapToInt(ResumeSkillDto::getLevel).average().orElse(0) + Math.min(1.5, mine.size() * 0.3));
            return RadarAxisDto.builder()
                    .axis(axis)
                    .mine(Math.round(level * 10) / 10.0)
                    .required(required)
                    .build();
        }).toList();
    }

    private static List<SkillTrendDto> buildTrends(JobPosting posting, SkillDictionary skills, String seed) {
        SeededRandom random = new SeededRandom(seed);
        return Stream.concat(posting.getRequired().stream(), posting.getPreferred().stream())
                .limit(TREND_SKILLS)
                .map(skill -> {
                    long base = Math.round(40 + skills.shareOf(skill) * 160);
                    double slope = skills.changeOf(skill) / 12.0;
                    List<Integer> series = IntStream.range(0, TREND_WEEKS)
                            .mapToObj(week -> (int) Math.max(2, Math.round(
                                    base * (1 + (slope * (week - 11)) / 100) + (random.next() - 0.5) * base * 0.12)))
                            .toList();
                    return SkillTrendDto.builder().skill(skill).series(series).build();
                })
                .toList();
    }

    private static List<ScoreItemDto> buildBreakdown(JobPosting posting, Resume resume, Map<String, Integer> levels,
                                                     SkillDictionary skills) {
        long requiredMet = posting.getRequired().stream().filter(skill -> levels.getOrDefault(skill, 0) >= 3).count();
        long preferredShown = posting.getPreferred().stream().filter(skill -> levels.getOrDefault(skill, 0) >= 2).count();
        double required = posting.getRequired().isEmpty() ? 1 : (double) requiredMet / posting.getRequired().size();
        double preferred = posting.getPreferred().isEmpty() ? 1 : (double) preferredShown / posting.getPreferred().size();
        double experience = Math.min(1, resume.getSkills().stream().filter(skill -> skill.getLevel() >= 3).count() / 6.0);
        List<String> rising = Stream.concat(posting.getRequired().stream(), posting.getPreferred().stream())
                .filter(skill -> skills.changeOf(skill) >= RISING_CHANGE)
                .toList();
        double recency = rising.isEmpty() ? 0.7 : (double) rising.stream().filter(skill -> levels.getOrDefault(skill, 0) > 0).count() / rising.size();

        return List.of(
                ScoreItemDto.builder().key(ScoreKey.REQUIRED).score(pct(required)).weight(0.45)
                        .note("필수 역량 " + posting.getRequired().size() + "개 중 " + requiredMet + "개를 충분히 보여줘요.").build(),
                ScoreItemDto.builder().key(ScoreKey.PREFERRED).score(pct(preferred)).weight(0.2)
                        .note("우대 역량 " + posting.getPreferred().size() + "개 중 " + preferredShown + "개가 서류에 보여요.").build(),
                ScoreItemDto.builder().key(ScoreKey.EXPERIENCE).score(pct(experience)).weight(0.2)
                        .note("프로젝트에서 직접 쓴 근거가 있는 스킬이 많을수록 높아요.").build(),
                ScoreItemDto.builder().key(ScoreKey.RECENCY).score(pct(recency)).weight(0.15)
                        .note("요즘 공고에서 요구가 늘고 있는 스킬을 얼마나 갖췄는지예요.").build()
        );
    }

    private static int pct(double value) {
        return (int) Math.round(value * 100);
    }

    private static List<RequirementCheckDto> buildChecks(JobPosting posting, Map<String, Integer> levels) {
        List<RequirementCheckDto> checks = new ArrayList<>();
        posting.getRequired().forEach(skill -> checks.add(checkOf(skill, Requirement.REQUIRED, levels)));
        posting.getPreferred().forEach(skill -> checks.add(checkOf(skill, Requirement.PREFERRED, levels)));
        return checks;
    }

    private static RequirementCheckDto checkOf(String skill, Requirement requirement, Map<String, Integer> levels) {
        int level = levels.getOrDefault(skill, 0);
        CheckStatus status = level >= 3 ? CheckStatus.MET : level > 0 ? CheckStatus.PARTIAL : CheckStatus.MISSING;
        return RequirementCheckDto.builder().skill(skill).requirement(requirement).status(status).build();
    }

    private static String buildSummary(JobPosting posting, int fit, List<SkillGapDto> gaps) {
        List<String> missing = gaps.stream()
                .filter(gap -> gap.getKind() == GapKind.MISSING && gap.getRequirement() == Requirement.REQUIRED)
                .map(SkillGapDto::getSkill).limit(3).toList();
        List<String> strengths = gaps.stream()
                .filter(gap -> gap.getKind() == GapKind.STRENGTH)
                .map(SkillGapDto::getSkill).limit(3).toList();
        String target = posting.getCompany().getName() + " " + posting.getTitle() + " 공고와";
        String head = fit >= 75 ? target + " 꽤 잘 맞아요." : fit >= 50 ? target + " 절반 넘게 맞아요." : target + "는 아직 거리가 있어요.";
        String strong = strengths.isEmpty() ? "" : " " + eunNeun(String.join(", ", strengths)) + " 서류에서 분명하게 드러나요.";
        String weak = missing.isEmpty()
                ? " 필수 역량은 모두 보여서, 우대 역량을 더하면 더 좋아져요."
                : " 다만 필수 역량 중 " + iGa(String.join(", ", missing)) + " 보이지 않아서, 이 부분을 채우면 점수가 크게 올라요.";
        return head + strong + weak;
    }
}
