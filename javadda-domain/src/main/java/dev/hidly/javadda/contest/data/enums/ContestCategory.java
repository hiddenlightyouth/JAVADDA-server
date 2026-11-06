package dev.hidly.javadda.contest.data.enums;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 공모전 분야예요. 사이트마다 분야 이름이 달라서("웹/모바일/IT", "IT/소프트웨어/게임", "게임/소프트웨어") 이 열두 가지로 모아요.
 * 사이트의 분야 이름을 / 와 쉼표로 나눈 낱말(token)마다 맞춰 보고, 제목에 해커톤이나 코딩 같은 말이 있으면 it을 더해요.
 */
public enum ContestCategory {
    IT("it", List.of("it", "웹", "모바일", "플래시", "소프트웨어", "게임", "앱", "sw", "코딩", "프로그래밍")),
    IDEA("idea", List.of("기획", "아이디어")),
    MARKETING("marketing", List.of("광고", "마케팅")),
    VIDEO("video", List.of("사진", "영상", "ucc", "영상/ucc")),
    DESIGN("design", List.of("디자인", "캐릭터", "웹툰", "만화", "공예", "순수미술")),
    NAMING("naming", List.of("네이밍", "슬로건", "브랜드")),
    WRITING("writing", List.of("문학", "글", "시나리오", "수기", "에세이")),
    SCIENCE("science", List.of("과학", "공학")),
    STARTUP("startup", List.of("창업", "취업")),
    THESIS("thesis", List.of("논문", "리포트", "학술")),
    ARTS("arts", List.of("예체능", "미술", "음악", "패션", "체육")),
    ETC("etc", List.of());

    private static final List<String> IT_TITLE_WORDS = List.of(
            "해커톤", "개발자", "앱 개발", "sw 개발", "서비스 개발", "소프트웨어", "sw", "코딩", "프로그래밍", "알고리즘", "데이터 분석", "빅데이터", "오픈소스");

    private final String id;
    private final List<String> tokens;

    ContestCategory(String id, List<String> tokens) {
        this.id = id;
        this.tokens = tokens;
    }

    public String id() {
        return id;
    }

    /** 사이트의 분야 이름들과 제목으로 분야를 정해요. 맞는 것이 없으면 etc 하나예요. */
    public static List<String> classify(List<String> sourceNames, String title) {
        Set<String> ids = new LinkedHashSet<>();
        for (String name : sourceNames) {
            for (String token : name.toLowerCase(Locale.ROOT).split("[/,·]")) {
                String word = token.strip();
                if (word.isEmpty()) {
                    continue;
                }
                for (ContestCategory category : values()) {
                    if (category.tokens.contains(word)) {
                        ids.add(category.id);
                    }
                }
            }
        }
        String lower = (title == null ? "" : title).toLowerCase(Locale.ROOT) + " ";
        if (IT_TITLE_WORDS.stream().anyMatch(lower::contains)) {
            ids.add(IT.id);
        }
        if (ids.isEmpty()) {
            ids.add(ETC.id);
        } else if (ids.size() > 1) {
            ids.remove(ETC.id);
        }
        return List.copyOf(ids);
    }
}
