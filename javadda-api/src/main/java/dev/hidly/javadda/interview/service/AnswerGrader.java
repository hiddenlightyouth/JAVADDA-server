package dev.hidly.javadda.interview.service;

import dev.hidly.javadda.interview.data.model.InterviewQuestionResponseDto;
import dev.hidly.javadda.interview.data.model.PracticeFeedbackResponseDto;
import dev.hidly.javadda.interview.data.enums.InterviewerPersona;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 연습 답변을 채점해요. 답변 포인트의 낱말이 들어 있는지, 숫자가 있는지, 흐름을 잇는 말이 있는지, 길이가 적당한지를 봐요.
 * 프론트엔드 `submitAnswer`와 같은 점수 규칙이에요. 고른 면접관이 다정하면 조금 후하게, 깐깐하면 박하게 매기고 말투를 바꿔요.
 */
@Component
public class AnswerGrader {
    private static final Pattern DIGIT = Pattern.compile("\\d");
    private static final Pattern STRUCTURE = Pattern.compile("(먼저|그래서|결과|이후|때문)");
    private static final Pattern TRAILING_PARTICLE = Pattern.compile("(을|를|이|가|은|는|에서|으로|로|와|과|의)$");

    public PracticeFeedbackResponseDto grade(InterviewQuestionResponseDto question, String answer) {
        return grade(question, answer, InterviewerPersona.BALANCED);
    }

    public PracticeFeedbackResponseDto grade(InterviewQuestionResponseDto question, String answer, InterviewerPersona persona) {
        String text = answer.strip();
        int words = text.isEmpty() ? 0 : text.split("\\s+").length;
        List<String> hits = question.getAnswerPoints().stream().filter(point -> mentions(text, point)).toList();
        boolean hasNumber = DIGIT.matcher(text).find();
        boolean structure = STRUCTURE.matcher(text).find();

        int score = 40 + hits.size() * 15 + (hasNumber ? 10 : 0) + (structure ? 10 : 0);
        if (words < 30) {
            score -= 15;
        }
        if (words > 220) {
            score -= 5;
        }
        score = Math.clamp(score + persona.getScoreShift(), 10, 98);

        List<String> good = new ArrayList<>();
        List<String> improve = new ArrayList<>();
        if (structure) {
            good.add("상황, 행동, 결과의 흐름이 보여서 따라가기 쉬워요.");
        }
        if (hasNumber) {
            good.add("숫자로 결과를 말해서 설득력이 있어요.");
        }
        if (hits.size() >= 2) {
            good.add("질문의 의도에 맞는 포인트를 짚었어요.");
        }
        if (words < 30) {
            improve.add("답이 짧아요. 상황을 한두 문장 더 설명하면 면접관이 맥락을 잡기 쉬워요.");
        }
        if (!hasNumber) {
            improve.add("결과를 숫자로 말해 보세요. 전과 후를 나란히 두면 좋아요.");
        }
        question.getAnswerPoints().stream()
                .filter(point -> !hits.contains(point))
                .limit(2)
                .forEach(point -> improve.add("빠진 포인트: " + point + "."));
        if (good.isEmpty()) {
            good.add("질문을 피하지 않고 답했어요.");
        }
        if (improve.isEmpty()) {
            improve.add("이대로도 좋아요. 꼬리 질문에 대한 답도 준비해 두세요.");
        }
        if (persona == InterviewerPersona.FRIENDLY) {
            good.add("끝까지 자기 경험으로 답하려는 태도가 좋았어요.");
        }
        if (persona == InterviewerPersona.STRICT && !hasNumber) {
            improve.addFirst("근거 없이 결론만 말하면 실제 면접에서는 바로 되물어요. 왜 그렇게 판단했는지 원리와 숫자로 말해 보세요.");
        }
        String followUp = persona == InterviewerPersona.STRICT
                ? "방금 답에서 가장 자신 없는 부분은 무엇이고, 그 한계를 어떻게 확인했나요?"
                : question.getFollowUp();
        String head = text.length() > 40 ? text.substring(0, 40) + "..." : text;

        return PracticeFeedbackResponseDto.builder()
                .score(score)
                .good(good)
                .improve(improve)
                .rephrase(List.of("\"" + head + "\"를 \"먼저 상황은 ~였고, 저는 ~했으며, 그 결과 ~였습니다\"의 순서로 다시 말해 보세요."))
                .followUp(followUp)
                .modelAnswer(modelAnswer(question))
                .build();
    }

    /**
     * AI가 없을 때의 모범 답변이에요. 답변 포인트를 상황, 행동, 결과의 순서로 이어서, 내 경험을 넣어 말할 틀을 보여줘요.
     * 지원자의 경험을 지어내지 않게 "제 경험에서는"처럼 비워 둘 자리를 말로 적어요.
     */
    static String modelAnswer(InterviewQuestionResponseDto question) {
        List<String> points = question.getAnswerPoints() == null ? List.of() : question.getAnswerPoints();
        StringBuilder text = new StringBuilder("먼저 제 경험에서 어떤 상황이었는지 한 문장으로 말씀드릴게요. ");
        if (!points.isEmpty()) {
            text.append("그 상황에서 ").append(String.join(", ", points.stream().limit(3).toList())).append("에 집중했어요. ");
        }
        text.append("제가 직접 한 일을 순서대로 설명하고, 그 결과가 숫자로 어떻게 달라졌는지 말씀드릴게요. ");
        text.append("마지막으로 이 경험에서 배운 점을 이 회사에서 어떻게 쓰고 싶은지로 마무리할게요.");
        return text.toString();
    }

    /** 답변 포인트의 낱말(조사를 뗀 두 글자 이상) 중 하나의 앞 두 글자가 답변에 있으면 짚은 것으로 봐요. */
    private static boolean mentions(String text, String point) {
        return Arrays.stream(point.split("\\s+"))
                .map(word -> TRAILING_PARTICLE.matcher(word).replaceAll(""))
                .filter(word -> word.length() >= 2)
                .anyMatch(word -> text.contains(word.substring(0, 2)));
    }
}
