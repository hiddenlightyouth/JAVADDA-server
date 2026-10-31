package dev.hidly.javadda.resume.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ResumeAnalyzerTest {

    /** PDF처럼 줄마다 끊긴 이력서예요. 제목 줄(교육, 활동)과 기간 줄에서 문단이 나뉘어야 해요. */
    private static final String PDF_TEXT = String.join("\n",
            "김하늘 신입 백엔드 개발자",
            "소개",
            "Java와 Spring Boot로 서비스를 처음부터 배포까지 만들어 본 신입 백엔드 개발자입니다.",
            "프로젝트",
            "동네 공동구매 플랫폼 (팀 프로젝트) 2025.03 ~ 2025.08",
            "마감 직전 참여 요청이 몰릴 때 생기는 인원 초과 문제를 Redis 분산 락으로 해결했습니다.",
            "스터디로그 (개인 프로젝트) 2025.12 ~ 2026.02",
            "JWT 기반 로그인과 토큰 재발급을 Spring Security 필터로 구현했습니다.",
            "교육",
            "한빛대학교 컴퓨터공학부 2023.03 ~ 2027.02 (졸업 예정)",
            "활동",
            "교내 알고리즘 스터디 운영 (2025), 백준 골드 2");

    @Test
    void 제목과_기간_줄에서_문단을_나눠요() {
        List<String> paragraphs = ResumeAnalyzer.splitBlocks(PDF_TEXT);

        assertThat(paragraphs).anySatisfy(paragraph -> assertThat(paragraph).startsWith("소개 Java와 Spring Boot"));
        assertThat(paragraphs).anySatisfy(paragraph -> assertThat(paragraph).startsWith("프로젝트 동네 공동구매").contains("Redis 분산 락").doesNotContain("스터디로그"));
        assertThat(paragraphs).anySatisfy(paragraph -> assertThat(paragraph).startsWith("프로젝트 스터디로그").contains("JWT"));
        assertThat(paragraphs).anySatisfy(paragraph -> assertThat(paragraph).startsWith("교육 한빛대학교").doesNotContain("알고리즘"));
        assertThat(paragraphs).anySatisfy(paragraph -> assertThat(paragraph).startsWith("활동 교내 알고리즘"));
    }
}
