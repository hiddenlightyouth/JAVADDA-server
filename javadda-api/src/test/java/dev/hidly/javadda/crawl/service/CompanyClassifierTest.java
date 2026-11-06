package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.company.data.enums.CompanyCategory;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompanyClassifierTest {
    @Test
    void 공공기관과_금융사는_규칙으로_정한다() {
        assertEquals(Optional.of(CompanyCategory.PUBLIC), CompanyClassifier.byRules("경상국립대학교병원", "공공기관"));
        assertEquals(Optional.of(CompanyCategory.PUBLIC), CompanyClassifier.byRules("한국전력공사", "공기업"));
        assertEquals(Optional.of(CompanyCategory.FINANCE), CompanyClassifier.byRules("교보생명보험", "기업"));
        assertEquals(Optional.empty(), CompanyClassifier.byRules("자화전자", "중견기업"));
    }

    @Test
    void AI_답을_분류로_읽는다() {
        assertEquals(Optional.of(CompanyCategory.IT_SERVICE), CompanyClassifier.categoryOf("it-service"));
        assertEquals(Optional.of(CompanyCategory.SAAS), CompanyClassifier.categoryOf(" SaaS "));
        assertEquals(Optional.empty(), CompanyClassifier.categoryOf("없는값"));
        assertEquals(Optional.empty(), CompanyClassifier.categoryOf(null));
    }
}
