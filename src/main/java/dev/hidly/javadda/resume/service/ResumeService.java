package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.github.data.exception.GithubRepoNotFoundException;
import dev.hidly.javadda.github.service.GithubRepoMaterials;
import dev.hidly.javadda.github.service.GithubService;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.progress.service.ProgressService;
import dev.hidly.javadda.resume.data.dto.ResumeGithubRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeLinkRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeProblemDto;
import dev.hidly.javadda.resume.data.dto.ResumePortfolioRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumePortfolioReviseRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumePortfolioSectionDto;
import dev.hidly.javadda.resume.data.dto.ResumeProjectDto;
import dev.hidly.javadda.resume.data.dto.ResumeProjectReviseRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeProjectsRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeResponseDto;
import dev.hidly.javadda.resume.data.dto.ResumeShelfResponseDto;
import dev.hidly.javadda.resume.data.dto.ResumeSkillDto;
import dev.hidly.javadda.resume.data.dto.ResumeSkillsRequestDto;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.resume.data.enums.PortfolioRevision;
import dev.hidly.javadda.resume.data.enums.PortfolioSection;
import dev.hidly.javadda.resume.data.enums.ProjectRevision;
import dev.hidly.javadda.resume.data.enums.ResumeSource;
import dev.hidly.javadda.resume.data.exception.ResumeFileInvalidException;
import dev.hidly.javadda.resume.data.exception.ResumeNotFoundException;
import dev.hidly.javadda.resume.data.exception.ResumeParseFailedException;
import dev.hidly.javadda.resume.data.repository.ResumeRepository;
import dev.hidly.javadda.skill.service.SkillDictionary;
import dev.hidly.javadda.skill.service.SkillService;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeService {
    private static final int MAX_NAME = 500;
    /** 문단으로 풀 때 걷어 내는 마크다운 기호(머리글, 굵게, 인용, 목록 기호)예요. */
    private static final Pattern MARKDOWN_MARKS = Pattern.compile("(?m)^\\s*(?:#{1,6}\\s+|>\\s?|[-*+]\\s+)|\\*\\*");

    private final ResumeRepository resumeRepository;
    private final AuthService authService;
    private final ResumeTextReader resumeTextReader;
    private final ResumeAiAnalyzer resumeAiAnalyzer;
    private final AiService aiService;
    private final ProgressService progressService;
    private final SkillService skillService;
    private final GithubService githubService;
    private final GithubRepoMaterials githubRepoMaterials;
    private final ResumeProjectWriter resumeProjectWriter;
    private final PortfolioWriter portfolioWriter;
    private final TransactionTemplate transactionTemplate;

    // ---------- 다른 도메인이 쓰는 조회 ----------

    @Transactional(readOnly = true)
    public Optional<Resume> findPrimaryResume(User user) {
        return resumeRepository.findFirstByUserAndPrimaryTrue(user);
    }

    @Transactional(readOnly = true)
    public Optional<Resume> findResume(User user, Long id) {
        return id == null ? Optional.empty() : resumeRepository.findByIdAndUser(id, user);
    }

    /** 리포트를 만든 서류예요. 지웠으면 대표 서류로 해요. */
    @Transactional(readOnly = true)
    public Optional<Resume> findResumeOrPrimary(User user, Long id) {
        return findResume(user, id).or(() -> findPrimaryResume(user));
    }

    private Resume getResumeEntity(User user, Long id) {
        return resumeRepository.findByIdAndUser(id, user)
                .orElseThrow(ResumeNotFoundException::new);
    }

    // ---------- API ----------

    @Transactional(readOnly = true)
    public GlobalResponse<ResumeShelfResponseDto> getShelf(String email) {
        User user = authService.getUserEntity(email);
        List<Resume> resumes = resumeRepository.findAllByUserOrderByUploadedAtDescIdDesc(user);

        return GlobalResponse.ok(
                ResumeShelfResponseDto.builder()
                        .primaryId(resumes.stream().filter(Resume::isPrimary).map(Resume::getId).findFirst().orElse(null))
                        .list(resumes.stream().map(ResumeResponseDto::from).toList())
                        .build()
        );
    }

    @Transactional(readOnly = true)
    public GlobalResponse<ResumeResponseDto> getResume(String email, Long id) {
        User user = authService.getUserEntity(email);
        return GlobalResponse.ok(ResumeResponseDto.from(getResumeEntity(user, id)));
    }

    /** PDF를 읽어 서류를 만들어요. 글자를 꺼내고 AI가 읽는 동안 트랜잭션을 잡지 않아요. */
    public GlobalResponse<ResumeResponseDto> uploadFile(String email, MultipartFile file, String aiModel, String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        User user = authService.getUserEntity(email);
        String fileName = file == null ? null : file.getOriginalFilename();
        if (fileName == null || !fileName.toLowerCase().endsWith(".pdf")) {
            progress.fail();
            throw new ResumeFileInvalidException();
        }
        Resume resume = tracked(progress, () -> {
            progress.stage("reading", 0, 12);
            String text = resumeTextReader.readPdf(file);
            return saveResume(user, fileName, ResumeSource.PDF, null, text, model, progress);
        });
        log.info("[uploadFile] PDF 서류 등록: {} ({}개 역량, {})", email, resume.getSkills().size(), resume.getAnalyzedBy());

        return GlobalResponse.ok(ResumeResponseDto.from(resume));
    }

    /** GitHub나 노션 링크를 읽어 서류를 만들어요. */
    public GlobalResponse<ResumeResponseDto> uploadLink(String email, ResumeLinkRequestDto resumeLinkRequestDto, String aiModel,
                                                        String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        User user = authService.getUserEntity(email);
        String link = resumeLinkRequestDto.getLink().strip();
        Resume resume = tracked(progress, () -> {
            progress.stage("reading", 0, 15);
            ResumeTextReader.LinkDocument document = resumeTextReader.readLink(link);
            String name = link.replaceFirst("(?i)^https?://", "");
            return saveResume(user, name, document.source(), link, document.text(), model, progress);
        });
        log.info("[uploadLink] 링크 서류 등록: {} ({}개 역량, {})", email, resume.getSkills().size(), resume.getAnalyzedBy());

        return GlobalResponse.ok(ResumeResponseDto.from(resume));
    }

    /**
     * 연결한 GitHub 계정으로 고른 레포(비공개 포함, 3개까지)를 읽고, 레포마다 이력서의 프로젝트 경험과 역량을 AI로 써서 서류 하나로 저장해요.
     * 레포마다 AI를 한 번씩 불러서 1분이 넘게 걸릴 수 있어요. 진행률은 reading(재료 모으기) 0에서 20, analyzing 92까지(레포마다 나눠요), saving 99까지예요.
     */
    public GlobalResponse<ResumeResponseDto> createFromGithub(String email, ResumeGithubRequestDto request, String aiModel, String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        User user = authService.getUserEntity(email);
        List<String> repos = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (String repo : request.getRepos()) {
            String name = repo == null ? "" : repo.strip();
            if (!GithubRepoMaterials.isRepoName(name)) {
                progress.fail();
                throw new GithubRepoNotFoundException();
            }
            if (seen.putIfAbsent(name.toLowerCase(Locale.ROOT), true) == null) {
                repos.add(name);
            }
        }

        Resume resume = tracked(progress, () -> {
            progress.stage("reading", 0, 20);
            GithubMaterials collected = githubService.withSession(user, session -> {
                List<GithubRepoMaterials.Material> materials = new ArrayList<>();
                for (String repo : repos) {
                    materials.add(githubRepoMaterials.collect(session, repo));
                    progress.fraction((double) materials.size() / repos.size());
                }
                return new GithubMaterials(session.login(), materials);
            });

            List<ResumeProjectDto> projects = new ArrayList<>();
            Map<String, ResumeSkillDto> skills = new LinkedHashMap<>();
            boolean byAi = false;
            for (int index = 0; index < collected.materials().size(); index++) {
                int size = collected.materials().size();
                progress.stage("analyzing", 20 + 72 * index / size, 20 + 72 * (index + 1) / size);
                ResumeProjectWriter.Result written = resumeProjectWriter.write(collected.materials().get(index), model, progress);
                projects.add(written.project());
                byAi |= written.byAi();
                for (ResumeSkillDto skill : written.skills()) {
                    skills.merge(skill.getName(), skill, (a, b) -> a.getLevel() >= b.getLevel() ? a : b);
                }
            }
            progress.stage("saving", 92, 99);
            if (skills.isEmpty() && projects.stream().allMatch(project -> project.getProblems().isEmpty())) {
                throw new ResumeParseFailedException();
            }

            String name = projects.size() == 1
                    ? projects.getFirst().getName()
                    : projects.getFirst().getName() + " 외 " + (projects.size() - 1) + "개 프로젝트";
            String link = projects.size() == 1 ? projects.getFirst().getUrl() : "https://github.com/" + collected.login();
            return resumeRepository.save(
                    Resume.builder()
                            .user(user)
                            .name(name.length() <= MAX_NAME ? name : name.substring(0, MAX_NAME))
                            .source(ResumeSource.GITHUB)
                            .link(link)
                            .uploadedAt(LocalDateTime.now())
                            .skills(skills.values().stream()
                                    .sorted(Comparator.comparing(ResumeSkillDto::getLevel).reversed())
                                    .limit(40)
                                    .toList())
                            .paragraphs(paragraphsOf(projects))
                            .projects(projects)
                            .analyzedBy(byAi ? model.map(AiService.AiModel::id).orElse(ResumeAiAnalyzer.RULES) : ResumeAiAnalyzer.RULES)
                            .primary(!resumeRepository.existsByUserAndPrimaryTrue(user))
                            .build()
            );
        });
        log.info("[createFromGithub] GitHub 서류 등록: {} ({}개 레포, {}개 역량, {})", email, repos.size(), resume.getSkills().size(), resume.getAnalyzedBy());

        return GlobalResponse.ok(ResumeResponseDto.from(resume));
    }

    /**
     * GitHub로 만든 서류의 문제 해결 경험 하나를 AI로 고치거나(shorter, concrete, numbers, rewrite, another), 새로 하나 더해요(add).
     * 재료는 6시간 안에 모은 것을 다시 써요. 진행률은 preparing 20까지, revising 97까지예요. 고친 서류 전체를 돌려줘요.
     */
    public GlobalResponse<ResumeResponseDto> reviseProject(String email, Long id, int projectIndex, ResumeProjectReviseRequestDto request,
                                                           String aiModel, String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        User user = authService.getUserEntity(email);
        Resume resume = getResumeEntity(user, id);
        List<ResumeProjectDto> projects = resume.getProjects() == null ? List.of() : resume.getProjects();
        ProjectRevision revision = ProjectRevision.from(request.getRevision()).orElse(null);
        Integer problemIndex = request.getProblem();
        boolean adding = revision == ProjectRevision.ADD;
        if (revision == null || projectIndex < 0 || projectIndex >= projects.size()
                || (!adding && (problemIndex == null || problemIndex >= projects.get(projectIndex).getProblems().size()))) {
            progress.fail();
            throw new InvalidParameterException();
        }
        ResumeProjectDto project = projects.get(projectIndex);
        ResumeProblemDto current = adding ? null : project.getProblems().get(problemIndex);
        List<String> avoid = projects.stream()
                .flatMap(item -> item.getProblems().stream())
                .filter(item -> item != current)
                .map(ResumeProblemDto::getTitle)
                .limit(10)
                .toList();

        Resume saved = tracked(progress, () -> {
            progress.stage("preparing", 0, 20);
            GithubRepoMaterials.Material material = githubService.withSession(user, session -> githubRepoMaterials.cached(session, project.getRepo()));
            progress.stage("revising", 20, 97);
            ResumeProblemDto written = resumeProjectWriter.revise(material, project, current, avoid, revision, model, progress);
            progress.stage("saving", 97, 99);
            return saveProject(user, id, projectIndex, target -> {
                List<ResumeProblemDto> problems = target.getProblems();
                if (adding || problemIndex >= problems.size()) {
                    problems.add(written);
                } else {
                    problems.set(problemIndex, written);
                }
            });
        });
        log.info("[reviseProject] 프로젝트 경험 고침: {} ({}, {})", email, project.getRepo(), revision.getValue());

        return GlobalResponse.ok(ResumeResponseDto.from(saved));
    }

    /**
     * GitHub 프로젝트의 포트폴리오 항목을 AI로 써요. 고른 항목만 새로 쓰고 나머지 항목은 그대로 둬요(비우면 여덟 항목 모두).
     * 여덟 항목을 한 번에 쓰면 30초에서 1분쯤 걸려요. 진행률은 preparing 15, writingPortfolio 97, saving 99예요.
     */
    public GlobalResponse<ResumeResponseDto> writePortfolio(String email, Long id, int projectIndex, ResumePortfolioRequestDto request,
                                                            String aiModel, String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        User user = authService.getUserEntity(email);
        ResumeProjectDto project = projectAt(getResumeEntity(user, id), projectIndex, progress);
        List<String> keys = request == null || request.getSections() == null ? List.of() : request.getSections();
        List<PortfolioSection> sections = keys.isEmpty()
                ? List.of(PortfolioSection.values())
                : keys.stream().map(key -> PortfolioSection.from(key).orElseThrow(InvalidParameterException::new)).distinct().toList();

        Resume saved = tracked(progress, () -> {
            progress.stage("preparing", 0, 15);
            GithubRepoMaterials.Material material = githubService.withSession(user, session -> githubRepoMaterials.cached(session, project.getRepo()));
            progress.stage("writingPortfolio", 15, 97);
            List<ResumePortfolioSectionDto> written = portfolioWriter.write(material, project, sections, model, progress);
            progress.stage("saving", 97, 99);
            return saveProject(user, id, projectIndex, target -> {
                Map<String, ResumePortfolioSectionDto> merged = new LinkedHashMap<>();
                portfolioOf(target).forEach(section -> merged.put(section.getKey(), section));
                written.forEach(section -> merged.put(section.getKey(), section));
                target.setPortfolio(ordered(merged));
            });
        });
        log.info("[writePortfolio] 포트폴리오 작성: {} ({}, {}개 항목)", email, project.getRepo(), sections.size());

        return GlobalResponse.ok(ResumeResponseDto.from(saved));
    }

    /** 포트폴리오 항목 하나를 요청대로 고쳐 써요. 진행률은 preparing 20, revising 97, saving 99예요. */
    public GlobalResponse<ResumeResponseDto> revisePortfolio(String email, Long id, int projectIndex, String sectionKey,
                                                             ResumePortfolioReviseRequestDto request, String aiModel, String progressId) {
        Optional<AiService.AiModel> model = aiService.resolve(aiModel);
        Progress progress = progressService.forRequest(email, progressId);
        User user = authService.getUserEntity(email);
        ResumeProjectDto project = projectAt(getResumeEntity(user, id), projectIndex, progress);
        PortfolioSection section = PortfolioSection.from(sectionKey).orElse(null);
        PortfolioRevision revision = PortfolioRevision.from(request.getRevision()).orElse(null);
        if (section == null || revision == null) {
            progress.fail();
            throw new InvalidParameterException();
        }
        String current = portfolioOf(project).stream()
                .filter(item -> section.getValue().equals(item.getKey()))
                .map(ResumePortfolioSectionDto::getContent)
                .findFirst()
                .orElse("");

        Resume saved = tracked(progress, () -> {
            progress.stage("preparing", 0, 20);
            GithubRepoMaterials.Material material = githubService.withSession(user, session -> githubRepoMaterials.cached(session, project.getRepo()));
            progress.stage("revising", 20, 97);
            ResumePortfolioSectionDto written = portfolioWriter.revise(material, section, current, revision, model, progress);
            progress.stage("saving", 97, 99);
            return saveProject(user, id, projectIndex, target -> {
                Map<String, ResumePortfolioSectionDto> merged = new LinkedHashMap<>();
                portfolioOf(target).forEach(item -> merged.put(item.getKey(), item));
                merged.put(written.getKey(), written);
                target.setPortfolio(ordered(merged));
            });
        });
        log.info("[revisePortfolio] 포트폴리오 고침: {} ({}, {}, {})", email, project.getRepo(), section.getValue(), revision.getValue());

        return GlobalResponse.ok(ResumeResponseDto.from(saved));
    }

    private static ResumeProjectDto projectAt(Resume resume, int index, Progress progress) {
        List<ResumeProjectDto> projects = resume.getProjects() == null ? List.of() : resume.getProjects();
        if (index < 0 || index >= projects.size()) {
            progress.fail();
            throw new InvalidParameterException();
        }
        return projects.get(index);
    }

    /** 프로젝트 하나를 고쳐 저장하고 문단을 다시 만들어요. AI가 쓰는 동안은 트랜잭션을 잡지 않고, 저장할 때 서류를 다시 읽어요. */
    private Resume saveProject(User user, Long id, int projectIndex, Consumer<ResumeProjectDto> change) {
        return transactionTemplate.execute(status -> {
            Resume target = getResumeEntity(user, id);
            List<ResumeProjectDto> next = copyProjects(target.getProjects());
            if (projectIndex >= next.size()) {
                throw new InvalidParameterException();
            }
            change.accept(next.get(projectIndex));
            target.setProjects(next);
            target.setParagraphs(paragraphsOf(next));
            return target;
        });
    }

    private static List<ResumePortfolioSectionDto> portfolioOf(ResumeProjectDto project) {
        return project.getPortfolio() == null ? List.of() : project.getPortfolio();
    }

    /** 항목 순서(PortfolioSection)대로 늘어놓고, 모르는 항목은 빼요. */
    private static List<ResumePortfolioSectionDto> ordered(Map<String, ResumePortfolioSectionDto> sections) {
        List<ResumePortfolioSectionDto> result = new ArrayList<>();
        for (PortfolioSection section : PortfolioSection.values()) {
            ResumePortfolioSectionDto item = sections.get(section.getValue());
            if (item != null && item.getContent() != null && !item.getContent().isBlank()) {
                result.add(PortfolioWriter.sectionOf(section, item.getContent()));
            }
        }
        return result;
    }

    /** 사용자가 직접 고친 프로젝트 경험을 저장해요. 레포, 주소, 공개 여부, 팀이나 개인, 기간은 저장된 값을 그대로 두고, 제목이 빈 경험은 빼요. */
    @Transactional
    public GlobalResponse<ResumeResponseDto> updateProjects(String email, Long id, ResumeProjectsRequestDto request) {
        User user = authService.getUserEntity(email);
        Resume resume = getResumeEntity(user, id);
        List<ResumeProjectDto> next = copyProjects(resume.getProjects());
        for (ResumeProjectDto project : next) {
            request.getProjects().stream()
                    .filter(edited -> edited.getRepo().equalsIgnoreCase(project.getRepo()))
                    .findFirst()
                    .ifPresent(edited -> {
                        String name = ResumeProjectWriter.tidyLine(edited.getName());
                        project.setName(name.isEmpty() ? project.getName() : name);
                        project.setHeadline(ResumeProjectWriter.tidyLine(edited.getHeadline()));
                        project.setSummary(ResumeProjectWriter.tidyLine(edited.getSummary()));
                        project.setRole(ResumeProjectWriter.tidyLine(edited.getRole()));
                        project.setStack(new ArrayList<>(new LinkedHashSet<>((edited.getStack() == null ? List.<String>of() : edited.getStack()).stream()
                                .map(ResumeProjectWriter::tidyLine)
                                .filter(item -> !item.isEmpty())
                                .toList())));
                        project.setProblems(new ArrayList<>((edited.getProblems() == null ? List.<ResumeProjectsRequestDto.Problem>of() : edited.getProblems()).stream()
                                .map(item -> ResumeProjectWriter.tidy(ResumeProblemDto.builder()
                                        .title(item.getTitle())
                                        .problem(item.getProblem())
                                        .cause(item.getCause())
                                        .solution(item.getSolution())
                                        .effect(item.getEffect())
                                        .decision(item.getDecision())
                                        .build()))
                                .filter(item -> !item.getTitle().isEmpty())
                                .toList()));
                        if (edited.getPortfolio() != null) {
                            Map<String, ResumePortfolioSectionDto> sections = new LinkedHashMap<>();
                            edited.getPortfolio().forEach(item -> sections.put(item.getKey(), ResumePortfolioSectionDto.builder()
                                    .key(item.getKey())
                                    .content(PortfolioWriter.clean(item.getContent()))
                                    .build()));
                            project.setPortfolio(ordered(sections));
                        }
                    });
        }
        resume.setProjects(next);
        resume.setParagraphs(paragraphsOf(next));

        return GlobalResponse.ok(ResumeResponseDto.from(resume));
    }

    /** JSON 컬럼은 값이 바뀌어야 저장돼서, 고칠 때는 새 목록을 만들어 바꿔 끼워요. */
    private static List<ResumeProjectDto> copyProjects(List<ResumeProjectDto> projects) {
        List<ResumeProjectDto> copy = new ArrayList<>();
        for (ResumeProjectDto project : projects == null ? List.<ResumeProjectDto>of() : projects) {
            copy.add(ResumeProjectDto.builder()
                    .repo(project.getRepo())
                    .url(project.getUrl())
                    .privateRepo(project.isPrivateRepo())
                    .name(project.getName())
                    .headline(project.getHeadline())
                    .kind(project.getKind())
                    .period(project.getPeriod())
                    .summary(project.getSummary())
                    .role(project.getRole())
                    .stack(new ArrayList<>(project.getStack()))
                    .problems(new ArrayList<>(project.getProblems()))
                    .portfolio(new ArrayList<>(portfolioOf(project)))
                    .build());
        }
        return copy;
    }

    private record GithubMaterials(String login, List<GithubRepoMaterials.Material> materials) {
    }

    /** 서류 검증과 예상 질문은 문단을 읽어서, 프로젝트 경험을 이력서의 문단처럼 풀어 둬요. */
    private static List<String> paragraphsOf(List<ResumeProjectDto> projects) {
        List<String> paragraphs = new ArrayList<>();
        for (ResumeProjectDto project : projects) {
            StringBuilder head = new StringBuilder(project.getName());
            if (!project.getHeadline().isBlank()) {
                head.append(": ").append(project.getHeadline());
            }
            List<String> meta = new ArrayList<>();
            meta.add("team".equals(project.getKind()) ? "팀 프로젝트" : "개인 프로젝트");
            if (!project.getPeriod().isBlank()) {
                meta.add(project.getPeriod());
            }
            head.append(" (").append(String.join(", ", meta)).append(")");
            if (!project.getSummary().isBlank()) {
                head.append("\n").append(project.getSummary());
            }
            paragraphs.add(head.toString());
            if (!project.getRole().isBlank()) {
                paragraphs.add("맡은 역할: " + project.getRole());
            }
            if (!project.getStack().isEmpty()) {
                paragraphs.add("기술 스택: " + String.join(", ", new LinkedHashSet<>(project.getStack())));
            }
            for (ResumeProblemDto problem : project.getProblems()) {
                StringBuilder text = new StringBuilder(problem.getTitle());
                appendPart(text, "문제", problem.getProblem());
                appendPart(text, "원인", problem.getCause());
                appendPart(text, "개선", problem.getSolution());
                appendPart(text, "효과", problem.getEffect());
                appendPart(text, "판단", problem.getDecision());
                paragraphs.add(text.toString());
            }
            for (ResumePortfolioSectionDto section : portfolioOf(project)) {
                paragraphs.add("포트폴리오 " + section.getTitle() + "\n" + MARKDOWN_MARKS.matcher(section.getContent()).replaceAll(""));
            }
        }
        return paragraphs;
    }

    private static void appendPart(StringBuilder text, String label, String value) {
        if (value != null && !value.isBlank()) {
            text.append("\n").append(label).append(": ").append(value.replace("\n", " "));
        }
    }

    /** 일이 실패하면 진행률을 failed로, 끝나면 done으로 남겨요. */
    private static <T> T tracked(Progress progress, java.util.function.Supplier<T> work) {
        try {
            T result = work.get();
            progress.complete();
            return result;
        } catch (RuntimeException e) {
            progress.fail();
            throw e;
        }
    }

    private Resume saveResume(User user, String name, ResumeSource source, String link, String text,
                              Optional<AiService.AiModel> model, Progress progress) {
        if (text == null || text.isBlank()) {
            throw new ResumeParseFailedException();
        }
        progress.stage("analyzing", progress.current(), 92);
        ResumeAiAnalyzer.Result analysis = resumeAiAnalyzer.analyze(text, name, source.getValue(), model, progress);
        progress.stage("saving", 92, 99);
        if (analysis.skills().isEmpty() && analysis.paragraphs().isEmpty()) {
            throw new ResumeParseFailedException();
        }

        return resumeRepository.save(
                Resume.builder()
                        .user(user)
                        .name(name.length() <= MAX_NAME ? name : name.substring(0, MAX_NAME))
                        .source(source)
                        .link(link)
                        .uploadedAt(LocalDateTime.now())
                        .skills(analysis.skills())
                        .paragraphs(analysis.paragraphs())
                        .analyzedBy(analysis.analyzedBy())
                        // 대표가 없을 때만 새 서류가 대표가 돼요.
                        .primary(!resumeRepository.existsByUserAndPrimaryTrue(user))
                        .build()
        );
    }

    /** 사용자가 고친 역량을 저장해요. 이름은 하나의 표기로 모으고, 같은 스킬은 마지막 것만 남겨요. */
    @Transactional
    public GlobalResponse<ResumeResponseDto> updateSkills(String email, Long id, ResumeSkillsRequestDto resumeSkillsRequestDto) {
        User user = authService.getUserEntity(email);
        Resume resume = getResumeEntity(user, id);
        SkillDictionary dictionary = skillService.getDictionary();

        Map<String, ResumeSkillDto> skills = new LinkedHashMap<>();
        for (ResumeSkillDto skill : resumeSkillsRequestDto.getSkills()) {
            String name = dictionary.canonical(skill.getName());
            skills.remove(name);
            skills.put(name, ResumeSkillDto.builder()
                    .name(name)
                    .level(skill.getLevel())
                    .evidence(skill.getEvidence() == null ? "" : skill.getEvidence())
                    .build());
        }
        resume.setSkills(List.copyOf(skills.values()));

        return GlobalResponse.ok(ResumeResponseDto.from(resume));
    }

    @Transactional
    public GlobalResponse<ResumeResponseDto> setPrimary(String email, Long id) {
        User user = authService.getUserEntity(email);
        Resume target = getResumeEntity(user, id);
        for (Resume resume : resumeRepository.findAllByUserOrderByUploadedAtDescIdDesc(user)) {
            resume.setPrimary(resume.getId().equals(target.getId()));
        }

        return GlobalResponse.ok(ResumeResponseDto.from(target));
    }

    /** 서류를 지워요. 대표를 지우면 남은 것 중 가장 최근 것이 대표가 돼요. */
    @Transactional
    public GlobalResponse<Void> deleteResume(String email, Long id) {
        User user = authService.getUserEntity(email);
        Resume resume = getResumeEntity(user, id);
        boolean wasPrimary = resume.isPrimary();
        resumeRepository.delete(resume);
        resumeRepository.flush();

        if (wasPrimary) {
            resumeRepository.findAllByUserOrderByUploadedAtDescIdDesc(user).stream()
                    .findFirst()
                    .ifPresent(next -> next.setPrimary(true));
        }

        return GlobalResponse.ok();
    }
}
