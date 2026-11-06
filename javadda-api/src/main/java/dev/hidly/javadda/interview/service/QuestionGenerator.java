package dev.hidly.javadda.interview.service;

import dev.hidly.javadda.common.text.SeededRandom;
import dev.hidly.javadda.interview.data.model.InterviewQuestionResponseDto;
import dev.hidly.javadda.interview.data.model.QuestionSourceDto;
import dev.hidly.javadda.interview.data.enums.QuestionCategory;
import dev.hidly.javadda.interview.data.enums.QuestionSourceType;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.report.data.model.SkillGapDto;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.data.enums.GapKind;
import dev.hidly.javadda.report.data.enums.Requirement;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.common.text.ResultPattern;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static dev.hidly.javadda.common.text.Josa.eulReul;
import static dev.hidly.javadda.common.text.Josa.iGa;

/**
 * 예상 면접 질문을 만들어요. 서류 문단, 강점, 부족한 필수 역량, 기업 기술 블로그, 직군별 기출에서 만들고
 * 나올 확률 순서로 돌려줘요. 같은 리포트면 늘 같은 질문과 아이디가 나와서, 연습 답변이 아이디로 질문을 찾아요.
 */
@Component
public class QuestionGenerator {
    private static final Pattern TEAMWORK = Pattern.compile("(협업|팀|PR|리뷰|소통|의견)");
    private static final int SNIPPET = 40;

    private record Corpus(String question, String label, String intent, List<String> points, String followUp, double probability) {
    }

    public List<InterviewQuestionResponseDto> generate(AnalysisReport report, Resume resume, Optional<String> latestBlogTitle) {
        JobPosting posting = report.getPosting();
        String company = posting.getCompany().getName();
        SeededRandom random = new SeededRandom("questions-" + report.getId());
        List<InterviewQuestionResponseDto> list = new ArrayList<>();
        List<String> paragraphs = resume.getParagraphs();

        // 숫자로 성과를 적은 문단은 면접에서 과정을 꼭 물어요.
        for (int index = 0; index < paragraphs.size(); index++) {
            String text = paragraphs.get(index);
            if (ResultPattern.hasResult(text)) {
                list.add(question("q-p-" + index,
                        "서류에 적은 \"" + snippet(text) + "\" 경험에서 문제를 어떻게 발견하고, 원인을 어떤 순서로 좁혀 갔나요?",
                        QuestionCategory.PROJECT, 0.92, QuestionSourceType.PARAGRAPH, "서류 " + (index + 1) + "문단",
                        "성과 뒤의 과정을 직접 했는지 확인해요.",
                        List.of("모니터링이나 사용자 피드백 등 발견 경로를 먼저 말해요", "가설을 세우고 측정한 순서를 말해요", "전과 후의 숫자를 나란히 말해요"),
                        "같은 문제가 다시 생기지 않게 무엇을 남겼나요?"));
                break;
            }
        }

        List<SkillGapDto> strengths = report.getGaps().stream().filter(gap -> gap.getKind() == GapKind.STRENGTH).limit(3).toList();
        for (int index = 0; index < strengths.size(); index++) {
            SkillGapDto gap = strengths.get(index);
            list.add(question("q-s-" + index,
                    gap.getExpectedQuestions().get(0).getQuestion(),
                    QuestionCategory.TECH, round(0.6 + random.next() * 0.25), QuestionSourceType.STRENGTH, "강점 " + gap.getSkill(),
                    eulReul(gap.getSkill()) + " 얼마나 깊이 이해하는지 봐요.",
                    gap.getExpectedQuestions().get(0).getPoints(),
                    gap.getExpectedQuestions().get(1).getQuestion()));
        }

        List<SkillGapDto> missing = report.getGaps().stream()
                .filter(gap -> gap.getKind() != GapKind.STRENGTH && gap.getRequirement() == Requirement.REQUIRED)
                .limit(2).toList();
        for (int index = 0; index < missing.size(); index++) {
            SkillGapDto gap = missing.get(index);
            boolean none = gap.getKind() == GapKind.MISSING;
            list.add(question("q-g-" + index,
                    none
                            ? eulReul(gap.getSkill()) + " 쓴 경험이 없는데, 입사 뒤 어떻게 익힐 계획인가요? 비슷한 개념을 다룬 경험이 있나요?"
                            : eulReul(gap.getSkill()) + " 써 봤다고 했는데, 어디까지 직접 해 봤고 어떤 부분이 아직 어려운가요?",
                    QuestionCategory.TECH, round(0.45 + random.next() * 0.2), QuestionSourceType.GAP,
                    (none ? "부족 " : "보완 ") + gap.getSkill(),
                    "빠지거나 약한 필수 역량을 어떻게 메울지 봐요. 솔직함과 학습 계획을 평가해요.",
                    List.of("모른다고 숨기지 않아요", "비슷한 개념을 다룬 경험을 연결해요", "지금 하고 있는 공부를 구체적으로 말해요"),
                    iGa(gap.getSkill()) + " 해결하는 문제는 무엇이라고 이해하고 있나요?"));
        }

        List<Corpus> corpus = corpusOf(posting.getFamily());
        for (int index = 0; index < corpus.size(); index++) {
            Corpus item = corpus.get(index);
            list.add(question("q-cs-" + index, item.question(), QuestionCategory.CS, item.probability(), QuestionSourceType.CORPUS,
                    item.label(), item.intent(), item.points(), item.followUp()));
        }

        list.add(question("q-b-0",
                latestBlogTitle
                        .map(title -> company + " 기술 블로그의 \"" + title + "\" 글을 읽어 봤나요? 그 팀이 왜 그런 선택을 했다고 생각하나요?")
                        .orElse(company + "의 서비스에서 기술적으로 가장 어려울 것 같은 부분은 무엇이고, 왜 그렇게 생각하나요?"),
                QuestionCategory.CULTURE, 0.47, latestBlogTitle.isPresent() ? QuestionSourceType.BLOG : QuestionSourceType.CORPUS,
                latestBlogTitle.isPresent() ? company + " 기술 블로그" : "컬처핏 공통 기출",
                "회사에 관심이 있는지, 기술 선택의 이유를 읽을 수 있는지 봐요.",
                List.of("글이나 서비스 하나를 골라 핵심을 요약해요", "그 팀의 선택 이유를 추측하고 근거를 말해요"),
                "본인이라면 다르게 했을 부분이 있나요?"));

        int teamwork = indexOf(paragraphs, TEAMWORK);
        list.add(question("q-c-0",
                "팀원과 의견이 갈렸던 경험과, 어떻게 결론을 냈는지 말해 주세요.",
                QuestionCategory.CULTURE, 0.66,
                teamwork >= 0 ? QuestionSourceType.PARAGRAPH : QuestionSourceType.CORPUS,
                teamwork >= 0 ? "서류 " + (teamwork + 1) + "문단" : "컬처핏 공통 기출",
                "협업 방식을 봐요. 서류에 적은 협업 경험과 이어서 물어요.",
                List.of("상황과 두 의견을 공정하게 말해요", "기준을 세워 결정한 과정을 말해요", "결과와 배운 점을 말해요"),
                "그 결정이 틀렸다는 것을 알게 되었다면 어떻게 하나요?"));

        list.sort(Comparator.comparingDouble(InterviewQuestionResponseDto::getProbability).reversed());
        return list;
    }

    private static List<Corpus> corpusOf(JobFamily family) {
        Corpus https = new Corpus("HTTP와 HTTPS의 차이, 그리고 TLS 핸드셰이크 과정을 설명해 주세요.", "네트워크 공통 기출",
                "네트워크 기초를 확인하는 단골 질문이에요.",
                List.of("암호화와 인증서의 역할을 나눠 말해요", "대칭키와 비대칭키가 어디에 쓰이는지 말해요"),
                "HTTPS를 쓰면 성능은 어떻게 달라지나요?", 0.58);
        Corpus isolation = new Corpus("트랜잭션 격리 수준을 설명하고, 실제로 어떤 수준을 왜 선택했는지 말해 주세요.", "데이터베이스 공통 기출",
                "데이터베이스 기초를 실무와 연결할 수 있는지 봐요.",
                List.of("네 단계와 각 단계가 막는 현상을 말해요", "기본값과 바꿔 본 경험을 말해요"),
                "데드락이 났을 때 어떻게 찾고 풀었나요?", 0.51);
        return switch (family) {
            case BACKEND -> List.of(https, isolation);
            case FRONTEND -> List.of(
                    new Corpus("브라우저가 HTML을 받아 화면에 그리기까지의 과정을 설명해 주세요.", "프론트엔드 공통 기출",
                            "렌더링 과정을 알고 성능 문제와 이을 수 있는지 봐요.",
                            List.of("파싱, 스타일 계산, 레이아웃, 페인트 순서로 말해요", "리플로우를 줄인 경험을 연결해요"),
                            "첫 화면이 느리다면 어디부터 확인하나요?", 0.6),
                    new Corpus("자바스크립트의 이벤트 루프와 마이크로태스크 큐가 어떻게 동작하는지 설명해 주세요.", "프론트엔드 공통 기출",
                            "비동기 코드의 실행 순서를 이해하는지 봐요.",
                            List.of("콜 스택과 태스크 큐를 나눠 말해요", "Promise와 setTimeout의 순서 차이를 예로 들어요"),
                            "화면이 멈추는 긴 작업은 어떻게 나누나요?", 0.52));
            case MOBILE -> List.of(
                    new Corpus("앱의 생명주기와, 백그라운드로 갔다 돌아올 때 상태를 지키는 방법을 설명해 주세요.", "모바일 공통 기출",
                            "앱 생명주기를 이해하는지 봐요.",
                            List.of("생명주기 단계를 순서대로 말해요", "상태를 저장하고 되살린 경험을 말해요"),
                            "메모리가 부족해 앱이 종료되면 어떻게 되나요?", 0.6),
                    https);
            case DATA -> List.of(
                    new Corpus("배치 처리와 스트림 처리의 차이와, 각각 어떤 상황에 맞는지 설명해 주세요.", "데이터 공통 기출",
                            "파이프라인 설계의 기본을 봐요.",
                            List.of("지연과 처리량의 차이로 나눠 말해요", "직접 만든 파이프라인을 예로 들어요"),
                            "데이터가 늦게 도착하면 어떻게 처리하나요?", 0.58),
                    isolation);
            case DEVOPS -> List.of(
                    new Corpus("컨테이너와 가상 머신의 차이, 그리고 쿠버네티스가 죽은 컨테이너를 어떻게 다시 띄우는지 설명해 주세요.", "DevOps 공통 기출",
                            "컨테이너 운영의 기본을 봐요.",
                            List.of("격리 방식의 차이를 말해요", "헬스 체크와 재시작 정책을 말해요"),
                            "배포 중 장애가 나면 어떻게 되돌리나요?", 0.6),
                    https);
            case OTHER -> List.of();
        };
    }

    private static InterviewQuestionResponseDto question(String id, String question, QuestionCategory category, double probability,
                                                         QuestionSourceType sourceType, String label, String intent,
                                                         List<String> answerPoints, String followUp) {
        return InterviewQuestionResponseDto.builder()
                .id(id)
                .question(question)
                .category(category)
                .probability(probability)
                .source(QuestionSourceDto.builder().type(sourceType).label(label).build())
                .intent(intent)
                .answerPoints(answerPoints)
                .followUp(followUp)
                .build();
    }

    private static int indexOf(List<String> paragraphs, Pattern pattern) {
        for (int index = 0; index < paragraphs.size(); index++) {
            if (pattern.matcher(paragraphs.get(index)).find()) {
                return index;
            }
        }
        return -1;
    }

    private static String snippet(String text) {
        return text.length() <= SNIPPET ? text : text.substring(0, SNIPPET).strip() + "...";
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
