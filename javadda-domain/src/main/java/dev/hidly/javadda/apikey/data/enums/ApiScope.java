package dev.hidly.javadda.apikey.data.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.hidly.javadda.common.response.ApiEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 외부에 여는 API의 권한이에요. API 키마다 받은 권한의 API만 부를 수 있어요.
 * 새 공개 API를 더하면 여기에 권한을 더하고 컨트롤러 메서드에 `@RequireScope`를 붙여요.
 */
@Getter
@RequiredArgsConstructor
public enum ApiScope implements ApiEnum {
    POSTINGS("postings:read", "채용 공고", "열린 공고 검색과 상세(직군, 경력, 지역, 마감, 필수와 우대 역량, 원문 주소)"),
    COMPANIES("companies:read", "기업", "기업 목록과 상세(업종, 분류, 사이트, 기술 블로그, 채용 중인 공고 수)"),
    SKILLS("skills:read", "기술 스택", "스킬 사전(레이더 축, 별칭), 공고에 적힌 비중과 6개월 변화, 추천 강의"),
    STATS("stats:read", "채용 통계", "직군, 경력, 기업, 분류별 공고 수와 많이 찾는 필수, 우대 역량"),
    BLOGS("blogs:read", "기술 블로그", "기업 기술 블로그 글 요약과 주제, 여러 기업의 흐름을 정리한 총정리"),
    CONTESTS("contests:read", "공모전", "마감하지 않은 공모전(주최, 분야, 접수 기간, 상금, 포스터, 링크)");

    @JsonValue
    private final String value;
    private final String label;
    private final String description;

    @JsonCreator
    public static ApiScope from(String value) {
        return ApiEnum.from(ApiScope.class, value);
    }
}
