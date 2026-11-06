package dev.hidly.javadda.resume.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.text.PiiMasker;
import dev.hidly.javadda.github.service.GithubRepoMaterials;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.resume.data.model.ResumePortfolioSectionDto;
import dev.hidly.javadda.resume.data.model.ResumeProjectDto;
import dev.hidly.javadda.resume.data.enums.PortfolioRevision;
import dev.hidly.javadda.resume.data.enums.PortfolioSection;
import dev.hidly.javadda.resume.data.exception.AiWriteFailedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * GitHub 프로젝트 하나의 포트폴리오 항목(프로젝트 소개, 개발 기간, 팀 구성, 기술 스택, 맡은 역할, 주요 기능, 문제 해결 경험, 성과와 배운 점)을 마크다운으로 써요.
 * 예전 Lofy(WhoIsLoafing)의 포트폴리오 만들기를 옮겼어요. 재료는 이력서의 프로젝트 경험과 같이 써요. AI를 쓸 수 없으면 C5031이에요.
 */
@Component
@RequiredArgsConstructor
public class PortfolioWriter {
    private static final Pattern DASH = Pattern.compile("[ \\t]*[\\u2014\\u2015][ \\t]*");
    private static final Pattern RANGE_DASH = Pattern.compile("[ \\t]*\\u2013[ \\t]*");
    private static final Pattern MIDDLE_DOT = Pattern.compile("[ \\t]*[\\u00b7\\u30fb\\u2027\\u2219][ \\t]*");
    private static final Pattern ARROW = Pattern.compile("[ \\t]*(?:[\\u2192\\u2190\\u2194\\u21d2\\u21d0\\u27a1\\u2794\\u279c]|->|=>)[ \\t]*");
    private static final Pattern EMOJI = Pattern.compile("\\p{IsExtended_Pictographic}|\\x{FE0F}");
    private static final Pattern BULLET = Pattern.compile("^(\\s*)[\\u2022\\u2219]\\s*");
    private static final Pattern HEADING = Pattern.compile("^#{1,2}\\s+");
    private static final int MAX_CONTENT = 6000;

    private final AiService aiService;

    record SectionGuide(String key, String title, String guide) {
    }

    record ProjectBrief(String name, String headline, String kind, String period, String role, List<String> stack) {
    }

    record WriteInput(String repo, String material, ProjectBrief project, List<SectionGuide> sections) {
    }

    record ReviseInput(String repo, String material, SectionGuide section, String current, String request) {
    }

    record AiSection(String key, String content) {
    }

    record AiPortfolio(List<AiSection> sections) {
    }

    record AiRevised(String content) {
    }

    /** 고른 항목을 한 번에 써요. 돌려주는 목록은 항목 순서(PortfolioSection)대로예요. */
    public List<ResumePortfolioSectionDto> write(GithubRepoMaterials.Material material, ResumeProjectDto project, List<PortfolioSection> sections,
                                                 Optional<AiService.AiModel> model, Progress progress) {
        if (model.isEmpty()) {
            throw new AiWriteFailedException();
        }
        ProjectBrief brief = new ProjectBrief(project.getName(), project.getHeadline(), project.getKind(), project.getPeriod(), project.getRole(),
                project.getStack());
        Optional<AiPortfolio> reply = aiService.generate(model, "portfolio",
                new WriteInput(material.repo(), PiiMasker.mask(material.text()), brief, sections.stream().map(PortfolioWriter::guideOf).toList()),
                AiPortfolio.class, 12000, progress, 900 * sections.size());
        if (reply.isEmpty() || reply.get().sections() == null) {
            throw new AiWriteFailedException();
        }
        Map<PortfolioSection, String> written = new LinkedHashMap<>();
        for (AiSection item : reply.get().sections()) {
            if (item == null) {
                continue;
            }
            PortfolioSection.from(item.key()).filter(sections::contains).ifPresent(section -> {
                String content = clean(item.content());
                if (!content.isEmpty()) {
                    written.putIfAbsent(section, content);
                }
            });
        }
        if (written.isEmpty()) {
            throw new AiWriteFailedException();
        }
        List<ResumePortfolioSectionDto> result = new ArrayList<>();
        for (PortfolioSection section : PortfolioSection.values()) {
            if (written.containsKey(section)) {
                result.add(sectionOf(section, written.get(section)));
            }
        }
        return result;
    }

    public ResumePortfolioSectionDto revise(GithubRepoMaterials.Material material, PortfolioSection section, String current, PortfolioRevision revision,
                                            Optional<AiService.AiModel> model, Progress progress) {
        if (model.isEmpty()) {
            throw new AiWriteFailedException();
        }
        Optional<AiRevised> reply = aiService.generate(model, "portfolio-revise",
                new ReviseInput(material.repo(), PiiMasker.mask(material.text()), guideOf(section), current == null || current.isBlank() ? "비어 있음" : current,
                        revision.getInstruction()),
                AiRevised.class, 4000, progress, Math.max(600, current == null ? 900 : current.length()));
        String content = reply.map(AiRevised::content).map(PortfolioWriter::clean).orElse("");
        if (content.isEmpty()) {
            throw new AiWriteFailedException();
        }
        return sectionOf(section, content);
    }

    public static ResumePortfolioSectionDto sectionOf(PortfolioSection section, String content) {
        return ResumePortfolioSectionDto.builder().key(section.getValue()).title(section.getTitle()).content(content).build();
    }

    private static SectionGuide guideOf(PortfolioSection section) {
        return new SectionGuide(section.getValue(), section.getTitle(), section.getGuide());
    }

    /** 화면에 쓰지 않는 특수문자를 걷어 내고, 항목 제목 크기의 머리글은 ###로 낮춰요. 사용자가 직접 고친 글에도 써요. */
    public static String clean(String text) {
        if (text == null) {
            return "";
        }
        List<String> lines = new ArrayList<>();
        for (String line : text.replace("\r\n", "\n").split("\n", -1)) {
            String next = BULLET.matcher(line).replaceAll("$1- ");
            next = HEADING.matcher(next).replaceAll("### ");
            next = DASH.matcher(next).replaceAll(", ");
            next = RANGE_DASH.matcher(next).replaceAll(" ~ ");
            next = MIDDLE_DOT.matcher(next).replaceAll(", ");
            next = ARROW.matcher(next).replaceAll(", ");
            next = EMOJI.matcher(next).replaceAll("");
            lines.add(next.stripTrailing());
        }
        String joined = String.join("\n", lines).replaceAll("\n{3,}", "\n\n").strip();
        return joined.length() <= MAX_CONTENT ? joined : joined.substring(0, MAX_CONTENT);
    }
}
