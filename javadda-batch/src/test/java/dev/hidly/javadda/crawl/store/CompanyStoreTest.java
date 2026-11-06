package dev.hidly.javadda.crawl.store;

import dev.hidly.javadda.crawl.store.CompanyStore;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompanyStoreTest {
    @Test
    void 공공기관으로_온_병원과_대학은_병원과_대학으로_적는다() {
        assertEquals("병원", CompanyStore.boardIndustry("분당서울대학교병원", "공공기관"));
        assertEquals("병원", CompanyStore.boardIndustry("국립중앙의료원", "공공기관"));
        assertEquals("대학", CompanyStore.boardIndustry("한국기술교육대학교", "공공기관"));
        assertEquals("대학", CompanyStore.boardIndustry("학교법인한국폴리텍", "공공기관"));
    }

    @Test
    void 그_밖의_업종은_그대로_둔다() {
        assertEquals("공공기관", CompanyStore.boardIndustry("한국개발연구원", "공공기관"));
        assertEquals("공기업", CompanyStore.boardIndustry("한국전력공사", "공기업"));
        assertEquals("중견기업", CompanyStore.boardIndustry("자화전자", "중견기업"));
        assertEquals("기업", CompanyStore.boardIndustry("어느회사", " "));
        assertEquals("기업", CompanyStore.boardIndustry("어느회사", null));
    }
}
