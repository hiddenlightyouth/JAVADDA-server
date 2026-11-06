package dev.hidly.javadda.resume.data.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

/** 포트폴리오 항목 하나를 AI로 고치는 요청이에요. 예전 Lofy의 PortfolioRevision을 옮겼어요. */
@Getter
@RequiredArgsConstructor
public enum PortfolioRevision {
    SHORTER("shorter", "핵심만 남기고 지금의 절반 정도 길이로 줄여 주세요."),
    LONGER("longer", "자료에서 확인되는 내용을 더해서 더 자세하게 써 주세요. 근거 없는 내용으로 길이만 늘리지 않아요."),
    NUMBERS("numbers", "자료에 있는 숫자(커밋 수, 기간, 비율, 기능 수 등)를 넣어서 성과가 숫자로 드러나게 고쳐 주세요."),
    FORMAL("formal", "채용 담당자가 읽는 글답게 더 전문적이고 단정한 말투로 다듬어 주세요."),
    LIST("list", "한눈에 읽히게 목록으로 정리해 주세요."),
    STORY("story", "목록 대신 자연스럽게 이어지는 문장으로 풀어 써 주세요."),
    REWRITE("rewrite", "같은 자료로 처음부터 다른 표현으로 다시 써 주세요.");

    private final String value;
    private final String instruction;

    public static Optional<PortfolioRevision> from(String value) {
        return Arrays.stream(values()).filter(item -> item.value.equalsIgnoreCase(value == null ? "" : value.strip())).findFirst();
    }
}
