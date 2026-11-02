package dev.hidly.javadda.interview.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 면접 연습에서 고른 가상 면접관의 성격이에요. 성격에 따라 채점의 엄격함, 피드백 말투, 꼬리 질문이 달라요.
 * description은 AI에게 넘기는 면접관 설명이고, scoreShift는 AI를 쓸 수 없을 때 규칙 점수에 더하는 값이에요.
 */
@Getter
@RequiredArgsConstructor
public enum InterviewerPersona implements ApiEnum {
    BALANCED("balanced", 0,
            "차분한 실무 팀장이에요. 기술과 경험을 고르게 보고, 잘한 점과 보완할 점을 균형 있게 짚어요. 점수는 보통의 기준으로 매겨요."),
    FRIENDLY("friendly", 6,
            "다정한 선배 개발자예요. 프로젝트 경험, 협업, 성장 과정을 중요하게 봐요. 잘한 점을 먼저 구체적으로 칭찬하고, 보완할 점은 다음에 이렇게 해 보자는 부드러운 말투로 적어요. "
                    + "점수는 노력과 경험의 흐름을 너그럽게 봐서 보통보다 조금 후하게 매겨요. 꼬리 질문은 경험을 더 풀어 말하게 하는 편안한 질문이에요."),
    STRICT("strict", -10,
            "깐깐한 기술 리드예요. 기술적 정확성, 원리에 대한 이해, 근거와 숫자를 엄격하게 봐요. 두루뭉술하거나 근거가 없는 답은 보통보다 점수를 낮게 매기고, "
                    + "보완할 점은 돌려 말하지 않고 정확히 무엇이 틀렸거나 빠졌는지 짚어요. 칭찬은 정말 잘한 것만 짧게 적어요. 꼬리 질문은 답의 빈틈이나 한계를 파고드는 압박 질문이에요.");

    @JsonValue
    private final String value;
    private final int scoreShift;
    private final String description;

    @JsonCreator
    public static InterviewerPersona from(String value) {
        return ApiEnum.from(InterviewerPersona.class, value);
    }

    /** 고르지 않았으면 실무 팀장이에요. */
    public static InterviewerPersona orDefault(InterviewerPersona persona) {
        return persona == null ? BALANCED : persona;
    }
}
