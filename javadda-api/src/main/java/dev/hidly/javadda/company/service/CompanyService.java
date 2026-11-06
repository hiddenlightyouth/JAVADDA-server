package dev.hidly.javadda.company.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.company.data.dto.CompanyResponseDto;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.data.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CompanyService {
    private final CompanyRepository companyRepository;

    /** 다른 도메인이 기업을 외래 키로 걸 때 써요. 기업을 읽지 않고 참조만 만들어요. */
    public Company getCompanyReference(String id) {
        return companyRepository.getReferenceById(id);
    }

    @Transactional
    public void setCategory(String id, CompanyCategory category) {
        companyRepository.findById(id).ifPresent(company -> company.setCategory(category));
    }

    @Transactional(readOnly = true)
    public GlobalResponse<List<CompanyResponseDto>> getCompanies() {
        return GlobalResponse.ok(
                companyRepository.findAllByOrderByDisplayOrderAsc().stream()
                        .map(CompanyResponseDto::from)
                        .toList()
        );
    }
}
