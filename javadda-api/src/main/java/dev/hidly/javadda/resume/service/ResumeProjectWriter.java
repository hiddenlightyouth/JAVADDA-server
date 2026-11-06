package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.text.PiiMasker;
import dev.hidly.javadda.github.service.GithubRepoMaterials;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.resume.data.model.ResumeProblemDto;
import dev.hidly.javadda.resume.data.model.ResumeProjectDto;
import dev.hidly.javadda.resume.data.model.ResumeSkillDto;
import dev.hidly.javadda.resume.data.enums.ProjectRevision;
import dev.hidly.javadda.resume.data.exception.AiWriteFailedException;
import dev.hidly.javadda.skill.service.SkillDictionary;
import dev.hidly.javadda.skill.service.SkillService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * GitHub 레포 하나의 재료로 이력서의 프로젝트 경험(한 줄 소개, 역할, 기술 스택, 문제 해결 경험)과 역량을 써요.
 * 예전 Lofy(WhoIsLoafing)의 이력서 만들기를 옮겼어요. AI를 쓸 수 없으면 레포 설명과 언어, 스킬 사전으로 어림해요.
 * 자료에 이름이 나오지 않는 스킬은 지어냈을 수 있어서 숙련도를 2까지 낮춰요.
 */
@Component
@RequiredArgsConstructor
public class ResumeProjectWriter {
    private static final int MAX_STACK = 10;
    private static final int MAX_PROBLEMS = 4;
    private static final int MAX_LINES = 3;
    private static final int MAX_SKILLS = 20;
    private static final int MAX_EVIDENCE = 200;
    private static final int UNPROVEN_LEVEL = 2;
    private static final Duration ONGOING_WITHIN = Duration.ofDays(30);
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy.MM");
    private static final Pattern LIST_MARK = Pattern.compile("^\\s*(?:[-*+]|\\d+[.)])\\s+");
    private static final Pattern SPECIAL = Pattern.compile("\\s*[\\u2014\\u2013\\u00b7\\u2192\\u2190\\u21d2]\\s*");

    private final AiService aiService;
    private final SkillService skillService;
    private final ResumeAnalyzer ruleAnalyzer;

    public record Result(ResumeProjectDto project, List<ResumeSkillDto> skills, boolean byAi) {
    }

    record AiProblem(String title, String problem, String cause, String solution, String effect, String decision) {
    }

    record AiSkill(String name, int level, String evidence) {
    }

    record AiProject(String name, String headline, String summary, String role, List<String> stack, List<AiProblem> problems,
                     List<AiSkill> skills) {
    }

    record Input(String repo, boolean privateRepo, List<String> knownSkills, String material) {
    }

    record ProjectBrief(String name, String headline, String role, List<String> stack) {
    }

    record ReviseInput(String repo, String material, ProjectBrief project, ResumeProblemDto current, List<String> avoid, String request) {
    }

    public Result write(GithubRepoMaterials.Material material, Optional<AiService.AiModel> model, Progress progress) {
        SkillDictionary dictionary = skillService.getDictionary();
        String text = PiiMasker.mask(material.text());
        Optional<AiProject> reply = aiService.generate(model, "github-project",
                new Input(material.repo(), material.privateRepo(), dictionary.names(), text), AiProject.class, 8000, progress, 3_500);

        ResumeProjectDto.ResumeProjectDtoBuilder project = ResumeProjectDto.builder()
                .repo(material.repo())
                .url(material.url())
                .privateRepo(material.privateRepo())
                .kind(material.members() > 1 ? "team" : "personal")
                .period(period(material));

        if (reply.isEmpty() || reply.get().headline() == null) {
            return byRules(material, text, project, dictionary);
        }
        AiProject written = reply.get();
        List<ResumeProblemDto> problems = new ArrayList<>();
        for (AiProblem problem : written.problems() == null ? List.<AiProblem>of() : written.problems()) {
            if (problem == null) {
                continue;
            }
            ResumeProblemDto cleaned = ResumeProblemDto.builder()
                    .title(line(problem.title()))
                    .problem(lines(problem.problem()))
                    .cause(lines(problem.cause()))
                    .solution(lines(problem.solution()))
                    .effect(lines(problem.effect()))
                    .decision(lines(problem.decision()))
                    .build();
            if (!cleaned.getTitle().isEmpty() && !cleaned.getSolution().isEmpty() && problems.size() < MAX_PROBLEMS) {
                problems.add(cleaned);
            }
        }
        List<String> stack = new ArrayList<>(new LinkedHashSet<>((written.stack() == null ? List.<String>of() : written.stack()).stream()
                .map(ResumeProjectWriter::line)
                .filter(name -> !name.isEmpty())
                .map(dictionary::canonical)
                .toList()));

        String haystack = normalize(text + " " + String.join(" ", stack));
        Map<String, ResumeSkillDto> skills = new LinkedHashMap<>();
        for (AiSkill skill : written.skills() == null ? List.<AiSkill>of() : written.skills()) {
            if (skill == null || skill.name() == null || skill.name().isBlank()) {
                continue;
            }
            String name = dictionary.canonical(skill.name().strip());
            boolean proven = dictionary.termsOf(name).stream().anyMatch(term -> haystack.contains(normalize(term)))
                    || haystack.contains(normalize(name));
            int level = Math.clamp(skill.level(), 1, 5);
            String evidence = line(skill.evidence());
            if (!proven) {
                level = Math.min(level, UNPROVEN_LEVEL);
            }
            ResumeSkillDto candidate = ResumeSkillDto.builder()
                    .name(name.length() <= 100 ? name : name.substring(0, 100))
                    .level(level)
                    .evidence(evidence(material, evidence))
                    .build();
            skills.merge(candidate.getName(), candidate, (a, b) -> a.getLevel() >= b.getLevel() ? a : b);
        }

        return new Result(
                project.name(line(written.name()).isEmpty() ? material.name() : line(written.name()))
                        .headline(line(written.headline()))
                        .summary(line(written.summary()))
                        .role(line(written.role()))
                        .stack(stack.stream().limit(MAX_STACK).toList())
                        .problems(problems)
                        .build(),
                skills.values().stream().limit(MAX_SKILLS).toList(),
                true);
    }

    /**
     * 문제 해결 경험 하나를 요청대로 고치거나(current가 있을 때), 새로 하나 써요(current가 없을 때).
     * avoid는 이 서류에 이미 있는 다른 경험의 제목이라 겹치지 않게 골라요. AI를 쓸 수 없거나 실패하면 C5031이에요.
     */
    public ResumeProblemDto revise(GithubRepoMaterials.Material material, ResumeProjectDto project, ResumeProblemDto current,
                                   List<String> avoid, ProjectRevision revision, Optional<AiService.AiModel> model, Progress progress) {
        if (model.isEmpty()) {
            throw new AiWriteFailedException();
        }
        ProjectBrief brief = new ProjectBrief(project.getName(), project.getHeadline(), project.getRole(), project.getStack());
        Optional<AiProblem> reply = aiService.generate(model, "github-problem",
                new ReviseInput(material.repo(), PiiMasker.mask(material.text()), brief, current, avoid, revision.getInstruction()),
                AiProblem.class, 3000, progress, 700);
        if (reply.isEmpty()) {
            throw new AiWriteFailedException();
        }
        AiProblem problem = reply.get();
        ResumeProblemDto cleaned = ResumeProblemDto.builder()
                .title(line(problem.title()))
                .problem(lines(problem.problem()))
                .cause(lines(problem.cause()))
                .solution(lines(problem.solution()))
                .effect(lines(problem.effect()))
                .decision(lines(problem.decision()))
                .build();
        if (cleaned.getTitle().isEmpty() || cleaned.getSolution().isEmpty()) {
            throw new AiWriteFailedException();
        }
        return cleaned;
    }

    /** 사용자가 직접 고친 글도 화면에 쓰지 않는 특수문자를 걷어 내요. 칸 모양(한 줄, 세 줄)은 그대로 맞춰요. */
    public static ResumeProblemDto tidy(ResumeProblemDto problem) {
        return ResumeProblemDto.builder()
                .title(line(problem.getTitle()))
                .problem(lines(problem.getProblem()))
                .cause(lines(problem.getCause()))
                .solution(lines(problem.getSolution()))
                .effect(lines(problem.getEffect()))
                .decision(lines(problem.getDecision()))
                .build();
    }

    public static String tidyLine(String text) {
        return line(text);
    }

    /** AI 없이 레포 설명과 언어, 스킬 사전으로 채워요. 문제 해결 경험은 비워 둬요. */
    private Result byRules(GithubRepoMaterials.Material material, String text, ResumeProjectDto.ResumeProjectDtoBuilder project,
                           SkillDictionary dictionary) {
        List<ResumeSkillDto> skills = ruleAnalyzer.analyze(text).skills().stream()
                .map(skill -> ResumeSkillDto.builder()
                        .name(skill.getName())
                        .level(skill.getLevel())
                        .evidence(evidence(material, "레포의 코드와 의존성 파일에 나와요."))
                        .build())
                .limit(MAX_SKILLS)
                .toList();
        LinkedHashSet<String> stack = new LinkedHashSet<>();
        material.languages().forEach(language -> stack.add(dictionary.canonical(language)));
        skills.forEach(skill -> stack.add(skill.getName()));
        return new Result(
                project.name(material.name())
                        .headline(line(material.description()))
                        .summary("")
                        .role("")
                        .stack(stack.stream().limit(MAX_STACK).toList())
                        .problems(List.of())
                        .build(),
                skills,
                false);
    }

    /** 근거 앞에 어느 레포에서 읽었는지 붙여요. 서류가 여러 레포로 되어 있어도 알아보게요. */
    private static String evidence(GithubRepoMaterials.Material material, String evidence) {
        String text = material.name() + ": " + (evidence == null ? "" : evidence);
        return text.length() <= MAX_EVIDENCE ? text : text.substring(0, MAX_EVIDENCE - 3) + "...";
    }

    /** 레포를 만든 달부터 마지막으로 푸시한 달까지예요. 30일 안에 푸시했으면 진행 중이에요. 날짜는 한국 시간으로 세요. */
    private static String period(GithubRepoMaterials.Material material) {
        Optional<ZonedDateTime> start = month(material.createdAt());
        if (start.isEmpty()) {
            return "";
        }
        Optional<ZonedDateTime> pushed = month(material.pushedAt());
        boolean ongoing = pushed.isEmpty() || pushed.get().toInstant().isAfter(Instant.now().minus(ONGOING_WITHIN));
        return MONTH.format(start.get()) + " ~ " + (ongoing ? "진행 중" : MONTH.format(pushed.get()));
    }

    private static Optional<ZonedDateTime> month(String value) {
        try {
            return value == null || value.isBlank() ? Optional.empty() : Optional.of(Instant.parse(value).atZone(ZONE));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** 한 줄로 보여주는 칸이라 줄바꿈과 목록 기호를 걷어 내요. */
    private static String line(String text) {
        if (text == null) {
            return "";
        }
        return clean(LIST_MARK.matcher(text).replaceAll("")).replaceAll("\\s*\\n\\s*", " ").strip();
    }

    /** 문제 해결 칸은 세 줄까지 써요. 줄마다 목록 기호와 굵게 표시를 걷어 내요. */
    private static String lines(String text) {
        if (text == null) {
            return "";
        }
        List<String> kept = new ArrayList<>();
        for (String raw : clean(text).split("\\n")) {
            String item = LIST_MARK.matcher(raw).replaceAll("").replace("**", "").strip();
            if (!item.isEmpty() && kept.size() < MAX_LINES) {
                kept.add(item);
            }
        }
        return String.join("\n", kept);
    }

    /** 화면에 쓰지 않는 특수문자(긴 대시, 가운데점, 화살표)를 쉼표로 바꿔요. */
    private static String clean(String text) {
        return SPECIAL.matcher(text).replaceAll(", ").replaceAll(",\\s*,", ",").replaceAll(" {2,}", " ");
    }

    private static String normalize(String text) {
        return text.replaceAll("\\s+", "").toLowerCase();
    }
}
