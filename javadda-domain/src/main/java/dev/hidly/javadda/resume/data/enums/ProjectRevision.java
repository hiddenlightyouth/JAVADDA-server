package dev.hidly.javadda.resume.data.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

/** GitHub로 만든 문제 해결 경험 하나를 AI로 고치는 요청이에요. 예전 Lofy의 이력서 고치기(ResumeRevision)를 옮겼어요. */
@Getter
@RequiredArgsConstructor
public enum ProjectRevision {
    SHORTER("shorter", "칸마다 핵심만 남기고 지금보다 짧게 줄여 주세요. 한 칸은 한 줄 안에 들어오게 써요."),
    CONCRETE("concrete", "자료에서 확인되는 기술 이름, 설정 값, 구현 방법을 더해서 더 구체적으로 써 주세요. 근거 없는 내용으로 길이만 늘리지 않아요."),
    NUMBERS("numbers", "자료에 있는 숫자(건수, 시간, 비율, 개수 등)를 넣어서 효과가 숫자로 드러나게 고쳐 주세요. 자료로 알 수 없는 수치는 빈칸으로 남겨요."),
    REWRITE("rewrite", "같은 경험을 처음부터 다른 표현으로 다시 써 주세요."),
    ANOTHER("another", "지금 경험과 avoid에 적힌 경험은 빼고, 자료에서 다른 문제 해결 경험을 하나 골라 새로 써 주세요."),
    ADD("add", "avoid에 적힌 경험은 빼고, 자료에서 이력서에 넣을 만한 문제 해결 경험을 하나 골라 새로 써 주세요.");

    private final String value;
    private final String instruction;

    public static Optional<ProjectRevision> from(String value) {
        return Arrays.stream(values()).filter(item -> item.value.equalsIgnoreCase(value == null ? "" : value.strip())).findFirst();
    }
}
