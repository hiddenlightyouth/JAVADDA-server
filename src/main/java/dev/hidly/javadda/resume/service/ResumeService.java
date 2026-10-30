package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.progress.service.ProgressService;
import dev.hidly.javadda.resume.data.dto.ResumeLinkRequestDto;
import dev.hidly.javadda.resume.data.dto.ResumeResponseDto;
import dev.hidly.javadda.resume.data.dto.ResumeShelfResponseDto;
import dev.hidly.javadda.resume.data.dto.ResumeSkillDto;
import dev.hidly.javadda.resume.data.dto.ResumeSkillsRequestDto;
import dev.hidly.javadda.resume.data.entity.Resume;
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
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeService {
    private static final int MAX_NAME = 500;

    private final ResumeRepository resumeRepository;
    private final AuthService authService;
    private final ResumeTextReader resumeTextReader;
    private final ResumeAiAnalyzer resumeAiAnalyzer;
    private final AiService aiService;
    private final ProgressService progressService;
    private final SkillService skillService;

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
