package dev.hidly.javadda.interview.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

/**
 * 면접 연습에서 고른 가상 면접관의 성격이에요. 성격에 따라 예상 질문, 채점의 엄격함, 피드백 말투, 꼬리 질문이 달라요.
 * description은 AI에게 넘기는 면접관 설명, questionFocus는 질문을 만들 때 넘기는 설명, focus는 AI를 쓸 수 없을 때 규칙 질문에서 고를 유형의 순서예요.
 * scoreShift는 AI를 쓸 수 없을 때 규칙 점수에 더하는 값이에요.
 * 면접관마다 만든 질문은 리포트의 질문 묶음 하나에 같이 저장하고, 아이디 앞부분(friendly-, strict-)으로 나눠요. 실무 팀장의 질문은 앞부분이 없어요(q-).
 */
@Getter
@RequiredArgsConstructor
public enum InterviewerPersona implements ApiEnum {
    BALANCED("balanced", 0, List.of(),
            "",
            "차분한 실무 팀장이에요. 기술과 경험을 고르게 보고, 잘한 점과 보완할 점을 균형 있게 짚어요. 점수는 보통의 기준으로 매겨요."),
    FRIENDLY("friendly", 6, List.of(QuestionCategory.PROJECT, QuestionCategory.CULTURE, QuestionCategory.TECH, QuestionCategory.CS),
            "다정한 선배 개발자가 묻는 질문이에요. 프로젝트 경험, 협업, 갈등을 풀어 간 과정, 성장과 회고를 중심으로 물어요(project와 culture를 절반 넘게). "
                    + "기술 질문도 경험에서 출발해서 \"그때 어떤 기술을 왜 골랐나요?\"처럼 이야기하듯 편안한 말투로 물어요. 압박하는 말은 쓰지 않아요.",
            "다정한 선배 개발자예요. 프로젝트 경험, 협업, 성장 과정을 중요하게 봐요. 잘한 점을 먼저 구체적으로 칭찬하고, 보완할 점은 다음에 이렇게 해 보자는 부드러운 말투로 적어요. "
                    + "점수는 노력과 경험의 흐름을 너그럽게 봐서 보통보다 조금 후하게 매겨요. 꼬리 질문은 경험을 더 풀어 말하게 하는 편안한 질문이에요."),
    STRICT("strict", -10, List.of(QuestionCategory.TECH, QuestionCategory.CS, QuestionCategory.PROJECT),
            "깐깐한 기술 리드가 묻는 질문이에요. 기술(tech)과 CS 기초(cs)를 깊게 묻고, 동작 원리, 트레이드오프, 장애와 한계 상황을 파고들어요. "
                    + "culture 질문은 만들지 않아요. 서류의 성과도 \"그 숫자는 어떻게 쟀고, 다른 방법과 비교했나요?\"처럼 근거를 따져 물어요. 질문은 짧고 단도직입적이에요.",
            "깐깐한 기술 리드예요. 기술적 정확성, 원리에 대한 이해, 근거와 숫자를 엄격하게 봐요. 두루뭉술하거나 근거가 없는 답은 보통보다 점수를 낮게 매기고, "
                    + "보완할 점은 돌려 말하지 않고 정확히 무엇이 틀렸거나 빠졌는지 짚어요. 칭찬은 정말 잘한 것만 짧게 적어요. 꼬리 질문은 답의 빈틈이나 한계를 파고드는 압박 질문이에요.");

    @JsonValue
    private final String value;
    private final int scoreShift;
    private final List<QuestionCategory> focus;
    private final String questionFocus;
    private final String description;

    @JsonCreator
    public static InterviewerPersona from(String value) {
        return ApiEnum.from(InterviewerPersona.class, value);
    }

    /** 이 면접관의 질문 아이디 앞부분이에요. 실무 팀장은 비어 있어요. */
    public String idPrefix() {
        return this == BALANCED ? "" : value + "-";
    }

    /** 질문 아이디로 어느 면접관의 질문인지 알아요. */
    public static InterviewerPersona ofQuestionId(String questionId) {
        for (InterviewerPersona persona : values()) {
            if (persona != BALANCED && questionId != null && questionId.startsWith(persona.idPrefix())) {
                return persona;
            }
        }
        return BALANCED;
    }

    /** 요청의 글자(balanced, friendly, strict)를 읽어요. 비어 있으면 실무 팀장이고, 모르는 값이면 400이에요. */
    public static InterviewerPersona parse(String value) {
        return value == null || value.isBlank() ? BALANCED : from(value);
    }

    /** 고르지 않았으면 실무 팀장이에요. */
    public static InterviewerPersona orDefault(InterviewerPersona persona) {
        return persona == null ? BALANCED : persona;
    }
}
