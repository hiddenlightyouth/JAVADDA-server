package dev.hidly.javadda.report.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.text.PiiMasker;
import dev.hidly.javadda.progress.service.Progress;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.report.data.model.ExpectedQuestionDto;
import dev.hidly.javadda.report.data.model.SkillGapDto;
import dev.hidly.javadda.report.data.enums.GapKind;
import dev.hidly.javadda.resume.data.model.ResumeSkillDto;
import dev.hidly.javadda.resume.data.entity.Resume;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 규칙으로 계산한 리포트의 글(해설, 갭 근거, 보완 방법, 어필 포인트, 예상 질문)을 AI가 서류와 공고에 맞춰 다시 써요.
 * 점수와 갭의 종류는 바꾸지 않아요. AI를 쓸 수 없으면 규칙의 글을 그대로 둬요.
 */
@Component
@RequiredArgsConstructor
public class ReportAiWriter {
    private static final int MAX_PARAGRAPHS = 8;
    /** 한 번에 글을 쓰는 갭 수예요. 갭을 이만큼씩 나눠 AI를 나란히 불러서, 가장 긴 한 번만큼만 기다려요. */
    private static final int GAPS_PER_CALL = 3;
    private static final ExecutorService PARALLEL = Executors.newVirtualThreadPerTaskExecutor();

    private final AiService aiService;

    record PostingInput(String company, String title, String family, String career, String summary,
                        List<String> required, List<String> preferred) {
    }

    record ResumeInput(List<ResumeSkillDto> skills, List<String> paragraphs) {
    }

    record GapInput(String skill, String kind, String requirement, String evidence) {
    }

    record Input(PostingInput posting, ResumeInput resume, int fitScore, List<GapInput> gaps, List<String> writeFor,
                 boolean writeSummary) {
    }

    record AiGap(String skill, String reason, List<String> actionPlan, List<String> appealPoints, String caution,
                 List<ExpectedQuestionDto> expectedQuestions) {
    }

    record AiReport(String summary, List<AiGap> gaps) {
    }

    /**
     * 다시 쓴 해설을 돌려줘요. 갭은 그 자리에서 고쳐요. AI를 못 쓰면 규칙의 해설이에요.
     * 갭을 GAPS_PER_CALL개씩 나눠 AI를 나란히 불러요(첫 묶음이 해설도 써요). 묶음마다 공고와 서류, 갭 전체를 같이 보내서 글의 맥락은 같아요.
     * 한 묶음이 실패하면 그 묶음의 갭만 규칙의 글로 남아요.
     */
    public String enrich(ReportCalculator.Result result, JobPosting posting, Resume resume, Optional<AiService.AiModel> model,
                         Progress progress) {
        if (model.isEmpty()) {
            progress.fraction(1);
            return result.summary();
        }
        PostingInput postingInput = new PostingInput(posting.getCompany().getName(), posting.getTitle(), posting.getFamily().getValue(),
                posting.getCareer().getValue(), posting.getSummary(), posting.getRequired(), posting.getPreferred());
        ResumeInput resumeInput = new ResumeInput(resume.getSkills(),
                resume.getParagraphs().stream().limit(MAX_PARAGRAPHS).map(PiiMasker::mask).toList());
        List<GapInput> gaps = result.gaps().stream()
                .map(gap -> new GapInput(gap.getSkill(), gap.getKind().getValue(), gap.getRequirement().getValue(),
                        gap.getEvidence() == null ? "" : gap.getEvidence()))
                .toList();

        List<List<String>> chunks = new ArrayList<>();
        for (int from = 0; from < gaps.size(); from += GAPS_PER_CALL) {
            chunks.add(gaps.subList(from, Math.min(gaps.size(), from + GAPS_PER_CALL)).stream().map(GapInput::skill).toList());
        }
        if (chunks.isEmpty()) {
            chunks.add(List.of());
        }
        List<Progress> parts = progress.split(chunks.size());
        List<CompletableFuture<Optional<AiReport>>> calls = new ArrayList<>();
        for (int index = 0; index < chunks.size(); index++) {
            boolean first = index == 0;
            List<String> writeFor = chunks.get(index);
            Progress part = parts.get(index);
            Input input = new Input(postingInput, resumeInput, result.fitScore(), gaps, writeFor, first);
            // 갭마다 근거, 계획, 질문 두 개를 써서 갭 수로 답의 길이를 어림해요. 첫 묶음은 해설만큼 더 길어요.
            int expectedChars = writeFor.size() * 480 + (first ? 400 : 60);
            calls.add(CompletableFuture.supplyAsync(
                    () -> aiService.generate(model, "report", input, AiReport.class, 6000, part, expectedChars), PARALLEL));
        }

        String summary = null;
        Map<String, AiGap> written = new HashMap<>();
        for (int index = 0; index < calls.size(); index++) {
            Optional<AiReport> reply = calls.get(index).join();
            if (reply.isEmpty()) {
                continue;
            }
            if (index == 0) {
                summary = reply.get().summary();
            }
            Set<String> allowed = chunks.get(index).stream().map(String::toLowerCase).collect(Collectors.toSet());
            if (reply.get().gaps() != null) {
                reply.get().gaps().stream()
                        .filter(gap -> gap != null && gap.skill() != null && allowed.contains(gap.skill().strip().toLowerCase()))
                        .forEach(gap -> written.putIfAbsent(gap.skill().strip().toLowerCase(), gap));
            }
        }
        for (SkillGapDto gap : result.gaps()) {
            AiGap ai = written.get(gap.getSkill().toLowerCase());
            if (ai != null) {
                merge(gap, ai);
            }
        }
        return summary == null || summary.isBlank() ? result.summary() : summary.strip();
    }

    private static void merge(SkillGapDto gap, AiGap ai) {
        boolean strength = gap.getKind() == GapKind.STRENGTH;
        if (notBlank(ai.reason())) {
            gap.setReason(ai.reason().strip());
        }
        if (!strength && hasItems(ai.actionPlan())) {
            gap.setActionPlan(clean(ai.actionPlan()));
        }
        if (strength && hasItems(ai.appealPoints())) {
            gap.setAppealPoints(clean(ai.appealPoints()));
        }
        if (strength && notBlank(ai.caution())) {
            gap.setCaution(ai.caution().strip());
        }
        if (ai.expectedQuestions() != null) {
            List<ExpectedQuestionDto> questions = ai.expectedQuestions().stream()
                    .filter(question -> question != null && notBlank(question.getQuestion()))
                    .map(question -> ExpectedQuestionDto.builder()
                            .question(question.getQuestion().strip())
                            .points(question.getPoints() == null ? List.of() : clean(question.getPoints()))
                            .build())
                    .toList();
            // 예상 질문 화면은 갭마다 질문 두 개를 써요. 둘이 안 되면 규칙의 질문을 그대로 둬요.
            if (questions.size() >= 2) {
                gap.setExpectedQuestions(questions);
            }
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean hasItems(List<String> values) {
        return values != null && values.stream().anyMatch(ReportAiWriter::notBlank);
    }

    private static List<String> clean(List<String> values) {
        return values.stream().filter(ReportAiWriter::notBlank).map(String::strip).toList();
    }
}
