package dev.hidly.javadda.company.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.company.data.dto.CompanyResponseDto;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.data.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import dev.hidly.javadda.crawl.service.source.RawPosting;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CompanyService {
    private final CompanyRepository companyRepository;

    /** 다른 도메인이 기업을 외래 키로 걸 때 써요. 기업을 읽지 않고 참조만 만들어요. */
    public Company getCompanyReference(String id) {
        return companyRepository.getReferenceById(id);
    }

    @Transactional(readOnly = true)
    public Optional<Company> findCompany(String id) {
        return companyRepository.findById(id);
    }

    /**
     * 고용24처럼 여러 기업이 모인 출처의 공고에서 기업을 찾고, 없으면 만들어요.
     * 사업자등록번호는 그대로 쓰면 주소와 응답에 드러나서, 해시로 아이디를 만들어요.
     */
    @Transactional
    public String ensureBoardCompany(RawPosting.Employer employer, String site) {
        String id = boardCompanyId(employer);
        if (companyRepository.existsById(id)) {
            return id;
        }
        String name = displayName(employer.name());
        companyRepository.save(Company.builder()
                .id(id)
                .name(trim(name, 255))
                .initial(name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase())
                .industry(employer.industry() == null || employer.industry().isBlank() ? "기업" : trim(employer.industry(), 255))
                .site(trim(site == null ? "" : site, 500))
                .displayOrder(Company.BOARD_ORDER)
                .build());
        return id;
    }

    public static String boardCompanyId(RawPosting.Employer employer) {
        String key = employer.key() == null || employer.key().isBlank() ? displayName(employer.name()) : employer.key();
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.strip().getBytes(StandardCharsets.UTF_8));
            return "w24-" + HexFormat.of().formatHex(hash, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** (주)나 주식회사를 빼야 머리글자가 기업 이름의 첫 글자가 돼요. */
    static String displayName(String name) {
        return name == null ? "" : name.replaceAll("\\(주\\)|㈜|주식회사", "").strip();
    }

    /** 아직 분류하지 않은 기업이에요. 한 번에 50곳까지 돌려줘요. */
    @Transactional(readOnly = true)
    public List<Company> findUnclassified() {
        return companyRepository.findTop50ByCategoryIsNullOrderByDisplayOrderAsc();
    }

    @Transactional
    public void setCategory(String id, CompanyCategory category) {
        companyRepository.findById(id).ifPresent(company -> company.setCategory(category));
    }

    private static String trim(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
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
