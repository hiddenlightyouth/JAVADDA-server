package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import dev.hidly.javadda.company.service.CompanyService;
import dev.hidly.javadda.posting.service.PostingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 아직 분류하지 않은 기업의 사업 분류를 정해요. 공공기관과 금융사는 이름과 업종으로 바로 정하고, 나머지만 공고를 읽어 AI에 물어요.
 * AI를 쓸 수 없으면 비워 두고 다음 모으기에서 다시 정해요. 틀린 분류는 company.category를 고치면 다시 바뀌지 않아요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompanyClassifier {
    private static final int POSTINGS_READ = 5;
    private static final Pattern PUBLIC = Pattern.compile("공공기관|공기업|준정부|기타공공");
    private static final Pattern FINANCE = Pattern.compile("은행|증권|보험|저축|카드|캐피탈|자산운용|금융");

    private final CompanyService companyService;
    private final PostingService postingService;
    private final AiService aiService;

    record Input(String name, String industry, List<String> postings) {
    }

    record AiCompany(String category) {
    }

    /** 분류한 기업 수를 돌려줘요. */
    public int classifyMissing(Optional<AiService.AiModel> model) {
        int classified = 0;
        for (Company company : companyService.findUnclassified()) {
            Optional<CompanyCategory> category = byRules(company.getName(), company.getIndustry());
            if (category.isEmpty()) {
                category = byAi(company, model);
            }
            if (category.isPresent()) {
                companyService.setCategory(company.getId(), category.get());
                classified++;
            }
        }
        if (classified > 0) {
            log.info("[classifyMissing] 기업 {}곳을 분류했어요", classified);
        }
        return classified;
    }

    static Optional<CompanyCategory> byRules(String name, String industry) {
        if (industry != null && PUBLIC.matcher(industry).find()) {
            return Optional.of(CompanyCategory.PUBLIC);
        }
        return name != null && FINANCE.matcher(name).find() ? Optional.of(CompanyCategory.FINANCE) : Optional.empty();
    }

    private Optional<CompanyCategory> byAi(Company company, Optional<AiService.AiModel> model) {
        Input input = new Input(company.getName(), company.getIndustry(), postingService.openPostingTexts(company.getId(), POSTINGS_READ));
        return aiService.generate(model, "company", input, AiCompany.class, 200).flatMap(reply -> categoryOf(reply.category()));
    }

    static Optional<CompanyCategory> categoryOf(String value) {
        for (CompanyCategory category : CompanyCategory.values()) {
            if (category.getValue().equalsIgnoreCase(value == null ? "" : value.strip())) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }
}
