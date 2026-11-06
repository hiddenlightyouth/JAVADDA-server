package dev.hidly.javadda.review.service;

import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.report.data.model.SkillGapDto;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.data.enums.GapKind;
import dev.hidly.javadda.report.data.enums.Requirement;
import dev.hidly.javadda.resume.data.model.ResumeSkillDto;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.review.data.model.DocumentReviewResponseDto;
import dev.hidly.javadda.review.data.model.ReviewParagraphDto;
import dev.hidly.javadda.review.data.enums.DocType;
import dev.hidly.javadda.review.data.enums.ParagraphTag;
import dev.hidly.javadda.skill.service.SkillDictionary;
import dev.hidly.javadda.common.text.ResultPattern;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static dev.hidly.javadda.common.text.Josa.eulReul;
import static dev.hidly.javadda.common.text.Josa.iGa;

/**
 * 서류를 공고에 맞춰 문단마다 읽어요. 문단에 공고의 역량이 나오는지, 성과가 숫자로 있는지, 맡은 역할과 배포 경험이 있는지를 보고
 * 좋아요(good), 고쳐요(fix), 빠졌어요(missing), 면접 예상(interview) 태그와 피드백을 붙여요.
 */
@Component
public class DocumentReviewer {
    private static final int MAX_PARAGRAPHS = 6;
    private static final Pattern ROLE = Pattern.compile("(맡|담당|역할|기여|리드|주도)");
    private static final Pattern PROJECT = Pattern.compile("(프로젝트|서비스|구현|개발|만들)");
    private static final Pattern PROBLEM_SOLVING = Pattern.compile("(원인|문제|해결|개선|줄였|높였)");
    private static final Pattern OPERATION = Pattern.compile("(?i)(배포|운영|모니터링|장애|AWS|Docker|CI/CD|GitHub Actions|Jenkins|Kubernetes)");

    public DocumentReviewResponseDto review(DocType docType, AnalysisReport report, Resume resume, SkillDictionary skills,
                                            Optional<String> latestBlogTitle) {
        Context context = new Context(report.getPosting(), report, resume, skills);
        List<ReviewParagraphDto> paragraphs = switch (docType) {
            case COVER_LETTER -> reviewCoverLetter(context);
            case RESUME -> reviewResume(context);
            case PORTFOLIO -> reviewPortfolio(context);
        };

        long good = paragraphs.stream().filter(paragraph -> paragraph.getTags().contains(ParagraphTag.GOOD)).count();
        int fitScore = (int) Math.min(100, Math.round(report.getFitScore() * 0.6 + (double) good / Math.max(1, paragraphs.size()) * 40));
        String docName = docNameOf(docType);
        String company = context.posting.getCompany().getName();
        String strength = context.strengths.isEmpty() ? "강점 스킬" : context.strengths.getFirst();

        return DocumentReviewResponseDto.builder()
                .docType(docType)
                .fitScore(fitScore)
                .summary(fitScore >= 70
                        ? iGa(docName) + " 공고의 핵심 역량을 대부분 건드려요. 표시된 문단만 다듬으면 돼요."
                        : iGa(docName) + " 공고의 핵심 역량과 절반쯤 이어져요. 빠진 역량에 대한 준비 계획을 더하면 부합도가 크게 올라요.")
                .paragraphs(paragraphs)
                .appealMore(List.of(
                        latestBlogTitle
                                .map(title -> iGa(company) + " 최근 기술 블로그에서 다룬 글(" + title + ")과 이어지는 경험이 있으면 한 줄 더해요.")
                                .orElse(iGa(company) + " 우대하는 " + String.join(", ", context.posting.getPreferred().stream().limit(2).toList())
                                        + " 쪽 경험이 있으면 한 줄 더해요."),
                        eulReul(strength) + " 쓴 프로젝트에서 내린 결정과 그 이유를 한 문장으로 적어요.",
                        "성과를 적을 때는 전과 후를 숫자로 나란히 두어요."))
                .reviewedAt(LocalDateTime.now())
                .build();
    }

    private static String docNameOf(DocType docType) {
        return switch (docType) {
            case COVER_LETTER -> "자기소개서";
            case RESUME -> "이력서";
            case PORTFOLIO -> "포트폴리오";
        };
    }

    // ---------- 자기소개서 ----------

    private static List<ReviewParagraphDto> reviewCoverLetter(Context context) {
        List<String> base = context.paragraphs();
        if (base.isEmpty()) {
            return List.of(emptyParagraph(DocType.COVER_LETTER));
        }
        List<ReviewParagraphDto> result = new ArrayList<>();
        for (int index = 0; index < base.size(); index++) {
            String text = base.get(index);
            List<String> mentioned = context.skillsIn(text);
            boolean number = ResultPattern.hasResult(text);
            boolean last = index == base.size() - 1;
            List<ParagraphTag> tags;
            String feedback;
            if (!mentioned.isEmpty() && number) {
                tags = List.of(ParagraphTag.GOOD, ParagraphTag.INTERVIEW);
                feedback = "숫자로 결과를 보여준 좋은 문단이에요. " + eulReul(mentioned.getFirst())
                        + " 쓰면서 원인을 어떻게 찾았는지를 면접에서 물을 가능성이 높아요. 분석 과정을 한 줄 더 적어 두면 좋아요.";
            } else if (!mentioned.isEmpty()) {
                tags = List.of(ParagraphTag.FIX);
                feedback = eulReul(String.join(", ", mentioned.stream().limit(2).toList()))
                        + " 쓴 경험은 보이지만 결과가 없어요. 전과 후를 숫자로 적으면 설득력이 올라요.";
            } else if (number) {
                tags = List.of(ParagraphTag.FIX, ParagraphTag.INTERVIEW);
                feedback = "성과가 숫자로 보여서 좋아요. 다만 공고의 역량(" + context.topRequired(2)
                        + ")과 이어지지 않아요. 이 일을 어떤 기술로 했는지 적어 주세요.";
            } else if (last && !context.missingRequired.isEmpty()) {
                tags = List.of(ParagraphTag.MISSING);
                feedback = "포부는 보이지만 " + String.join(", ", context.missingRequired.stream().limit(2).toList())
                        + "에 대한 준비 계획이 빠졌어요. 지금 공부 중인 것을 한 문장 더하면 빠진 역량이 채우는 중인 역량으로 읽혀요.";
            } else {
                tags = List.of(ParagraphTag.FIX);
                feedback = "문장이 일반적이에요. " + context.posting.getCompany().getName() + "의 " + context.posting.getTitle()
                        + "에서 하는 일(" + context.firstSentenceOfSummary() + ")과 이어지는 문장으로 바꾸면 부합도가 올라요.";
            }
            result.add(paragraph(DocType.COVER_LETTER, index, text, tags, feedback));
        }
        return result;
    }

    // ---------- 이력서 ----------

    private static List<ReviewParagraphDto> reviewResume(Context context) {
        List<ReviewParagraphDto> result = new ArrayList<>();
        List<String> names = context.resume.getSkills().stream().map(ResumeSkillDto::getName).toList();
        List<String> requiredShown = context.posting.getRequired().stream().filter(names::contains).toList();
        boolean requiredFirst = !requiredShown.isEmpty()
                && names.subList(0, requiredShown.size()).stream().allMatch(requiredShown::contains);
        result.add(paragraph(DocType.RESUME, result.size(), "기술 스택: " + String.join(", ", names),
                requiredFirst ? List.of(ParagraphTag.GOOD) : List.of(ParagraphTag.FIX),
                requiredFirst
                        ? "공고의 필수 역량이 앞에 있어서 읽는 사람이 바로 찾아요. 각 스킬 옆에 쓴 프로젝트를 적으면 더 좋아요."
                        : "나열만 되어 있어요. 공고의 필수 역량(" + context.topRequired(4)
                        + ") 순서로 앞에 두고, 각 스킬 옆에 어느 프로젝트에서 썼는지 적으면 읽는 사람이 바로 연결해요."));

        List<String> base = context.paragraphs();
        List<String> withNumbers = base.stream().filter(text -> ResultPattern.hasResult(text)).limit(2).toList();
        for (String text : withNumbers) {
            result.add(paragraph(DocType.RESUME, result.size(), text, List.of(ParagraphTag.GOOD, ParagraphTag.INTERVIEW),
                    "성과가 숫자로 적혀 있어서 좋아요. 이 문단에서 질문이 나올 확률이 높아요."));
        }
        if (withNumbers.isEmpty() && !base.isEmpty()) {
            result.add(paragraph(DocType.RESUME, result.size(), base.getFirst(), List.of(ParagraphTag.FIX),
                    "성과가 숫자로 드러나는 문단이 없어요. 응답 시간, 사용자 수, 줄인 비용처럼 전과 후를 숫자로 적어 주세요."));
        }
        if (base.stream().noneMatch(text -> ROLE.matcher(text).find())) {
            String text = base.stream().filter(item -> PROJECT.matcher(item).find()).findFirst()
                    .orElse(base.isEmpty() ? "프로젝트 경험" : base.getFirst());
            String strength = context.strengths.isEmpty() ? "강점" : context.strengths.getFirst();
            result.add(paragraph(DocType.RESUME, result.size(), text, List.of(ParagraphTag.MISSING),
                    "팀에서 맡은 역할이 빠졌어요. 기여한 기능과 비율을 적으면 " + iGa(strength) + " 더 설득력 있게 보여요."));
        }
        return result;
    }

    // ---------- 포트폴리오 ----------

    private static List<ReviewParagraphDto> reviewPortfolio(Context context) {
        List<String> base = context.paragraphs();
        List<ReviewParagraphDto> result = new ArrayList<>();
        List<String> projects = base.stream().filter(text -> PROJECT.matcher(text).find()).limit(3).toList();
        for (String text : projects.isEmpty() ? base.stream().limit(2).toList() : projects) {
            boolean complete = ResultPattern.hasResult(text) && PROBLEM_SOLVING.matcher(text).find();
            result.add(complete
                    ? paragraph(DocType.PORTFOLIO, result.size(), text, List.of(ParagraphTag.GOOD),
                    "문제, 원인, 해결, 결과가 한 문단에 다 있어요. 포트폴리오의 첫 사례로 두세요.")
                    : paragraph(DocType.PORTFOLIO, result.size(), text, List.of(ParagraphTag.FIX, ParagraphTag.INTERVIEW),
                    "무엇을 만들었는지는 보이지만 왜 이렇게 만들었는지가 없어요. 면접에서 설계 이유를 물어요. 결정 이유를 한 문단 더해 주세요."));
        }
        if (base.stream().noneMatch(text -> OPERATION.matcher(text).find())) {
            String infra = context.posting.getPreferred().stream()
                    .filter(skill -> context.skills.axisOf(skill).equals("인프라"))
                    .findFirst().orElse("Docker");
            result.add(paragraph(DocType.PORTFOLIO, result.size(), "배포와 운영", List.of(ParagraphTag.MISSING),
                    "어디에 어떻게 배포했는지, 장애가 났을 때 어떻게 대응했는지가 없어요. " + infra + " 같은 우대 역량과 이어 쓰면 좋아요."));
        }
        if (result.isEmpty()) {
            result.add(emptyParagraph(DocType.PORTFOLIO));
        }
        return result;
    }

    // ---------- 공통 ----------

    private static ReviewParagraphDto paragraph(DocType docType, int index, String text, List<ParagraphTag> tags, String feedback) {
        return ReviewParagraphDto.builder()
                .id(docType.getValue() + "-" + index)
                .text(text)
                .tags(tags)
                .feedback(feedback)
                .build();
    }

    private static ReviewParagraphDto emptyParagraph(DocType docType) {
        return paragraph(docType, 0, "읽은 문단 없음", List.of(ParagraphTag.MISSING),
                "서류에서 문단을 읽지 못했어요. 문장으로 된 경험 설명이 있는 PDF를 올리면 문단마다 피드백을 드려요.");
    }

    private static final class Context {
        private final JobPosting posting;
        private final Resume resume;
        private final SkillDictionary skills;
        private final List<String> missingRequired;
        private final List<String> strengths;

        private Context(JobPosting posting, AnalysisReport report, Resume resume, SkillDictionary skills) {
            this.posting = posting;
            this.resume = resume;
            this.skills = skills;
            this.missingRequired = report.getGaps().stream()
                    .filter(gap -> gap.getKind() == GapKind.MISSING && gap.getRequirement() == Requirement.REQUIRED)
                    .map(SkillGapDto::getSkill).toList();
            this.strengths = report.getGaps().stream()
                    .filter(gap -> gap.getKind() == GapKind.STRENGTH)
                    .map(SkillGapDto::getSkill).toList();
        }

        private List<String> paragraphs() {
            return resume.getParagraphs().stream().limit(MAX_PARAGRAPHS).toList();
        }

        private String topRequired(int count) {
            return String.join(", ", posting.getRequired().stream().limit(count).toList());
        }

        private String firstSentenceOfSummary() {
            String summary = posting.getSummary();
            int end = summary.indexOf('.');
            return end > 0 ? summary.substring(0, end) : summary;
        }

        /** 문단에 나온 공고의 역량이에요. 두 글자 이하 영어 별칭(go, os)은 다른 낱말과 헷갈려서 보지 않아요. */
        private List<String> skillsIn(String text) {
            String lower = text.toLowerCase(Locale.ROOT);
            return Stream.concat(posting.getRequired().stream(), posting.getPreferred().stream())
                    .distinct()
                    .filter(skill -> skills.termsOf(skill).stream()
                            .filter(term -> term.length() > 2 || !term.matches("[A-Za-z]+"))
                            .anyMatch(term -> lower.contains(term.toLowerCase(Locale.ROOT))))
                    .toList();
        }
    }
}
