package dev.hidly.javadda.resume.data.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

/** GitHub 프로젝트 포트폴리오의 항목이에요. 순서대로 보여줘요. 안내(guide)는 AI에 보내는 글이에요. 예전 Lofy의 PortfolioSection을 옮겼어요. */
@Getter
@RequiredArgsConstructor
public enum PortfolioSection {
    INTRO("intro", "프로젝트 소개",
            "어떤 고민에서 시작했는지, 누구의 어떤 문제를 푸는지, 그래서 무엇을 만들었는지를 이야기하듯 풀어요. 말투는 \"~했어요\", \"~이에요\"의 친근한 존댓말이에요. 흐름이 바뀌는 곳에는 \"### 실제 사용자에게 평가를 받기란 너무 어려운 일\"처럼 내용을 요약한 소제목을 달고, 핵심 기능은 번호 목록으로 정리해요."),
    PERIOD("period", "개발 기간",
            "레포를 만든 날과 마지막으로 푸시한 날로 개발 기간을 \"2025.03 ~ 2025.06 (약 4개월)\"처럼 한 줄로 적고, 커밋 수와 참여 인원으로 진행 규모를 한두 줄 덧붙여요. 물결표는 기간 표기에만 써요."),
    TEAM("team", "팀 구성",
            "분야(Backend, Frontend, Design 등)마다 굵은 글씨로 이름을 적고, 그 아래에 그 분야를 맡은 사람의 GitHub 아이디를 글머리 목록으로 적어요. 분야는 커밋 메시지로 짐작하고, 짐작할 수 없으면 분야 없이 아이디만 적어요. 혼자 만든 프로젝트면 개인 프로젝트라고 한 줄로 적어요."),
    STACK("stack", "기술 스택",
            "분야(Server, Backend, Frontend, Infra 등)마다 굵은 글씨로 이름을 적고, 그 아래에 기술 이름만 글머리 목록으로 적어요. 기술 이름은 공식 표기로 쓰고 설명은 붙이지 않아요. 의존성 파일과 설정 파일에서 확인되는 것만 적어요."),
    ROLE("role", "맡은 역할",
            "<me>가 맡은 분야(백엔드, 프론트엔드, 디자인 등)마다 굵은 글씨로 이름을 적어요. 그 아래에 인용(>) 한 줄로 그 분야에서 맡은 일을 \"~을 담당했습니다\"처럼 격식체 한 문장으로 요약하고, 이어서 한 일을 번호 목록으로 적어요. 세부 작업은 하위 번호 목록으로 들여 써요. 커밋 메시지와 PR 제목을 근거로 기능 단위로 묶고, 비중이 큰 것부터 적어요."),
    FEATURES("features", "주요 기능",
            "서비스의 주요 기능을 3개에서 6개 번호 목록으로 적어요. 기능마다 이름을 굵게 쓰고 무엇을 하는지 한 줄 덧붙여요. README와 커밋 기록으로 실제 구현이 확인되는 기능만 적어요."),
    TROUBLE("trouble", "문제 해결 경험",
            "커밋과 PR 기록에서 버그 수정, 성능 개선, 구조 개선처럼 문제를 해결한 흔적을 골라 한두 가지를 적어요. 하나마다 \"### 왜 ~했나요?\" 같은 질문형 소제목을 달고, 문제와 원인, 해결, 결과를 \"~했습니다\" 격식체로 풀어요. 기록만으로 원인이나 결과를 알 수 없으면 그 자리를 빈칸으로 남겨요."),
    RESULT("result", "성과와 배운 점",
            "자료로 확인되는 성과(배포, 스타 수, 기능 수 등)와 이 프로젝트에서 익힌 기술이나 협업 방식을 글머리 목록으로 적어요. 수치는 자료에 있는 것만 쓰고, 사용자 수 같은 운영 성과는 빈칸으로 남겨요.");

    private final String value;
    private final String title;
    private final String guide;

    public static Optional<PortfolioSection> from(String value) {
        return Arrays.stream(values()).filter(item -> item.value.equalsIgnoreCase(value == null ? "" : value.strip())).findFirst();
    }
}
