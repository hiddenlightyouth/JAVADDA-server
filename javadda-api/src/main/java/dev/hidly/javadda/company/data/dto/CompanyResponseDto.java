package dev.hidly.javadda.company.data.dto;

import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyResponseDto {
    private String id;
    private String name;
    private String initial;
    private String logo;
    private String industry;
    private String site;
    private String techBlog;
    /** 기업 버튼 줄에 보여줄 기업인지예요. 고용24로 들어온 기업은 공고에서만 보여요. */
    private boolean featured;
    /** 사업 분류. 아직 분류하지 않았으면 null이에요. */
    private CompanyCategory category;

    public static CompanyResponseDto from(Company company) {
        return CompanyResponseDto.builder()
                .id(company.getId())
                .name(company.getName())
                .initial(company.getInitial())
                .logo(company.getLogo())
                .industry(company.getIndustry())
                .site(company.getSite())
                .techBlog(company.getTechBlog())
                .featured(company.isFeatured())
                .category(company.getCategory())
                .build();
    }
}
