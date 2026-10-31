package dev.hidly.javadda.company.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.company.data.dto.CompanyResponseDto;
import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.data.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import dev.hidly.javadda.crawl.service.source.RawPosting;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Slf4j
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
                .industry(trim(boardIndustry(name, employer.industry()), 255))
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

    /** 고용24가 업종 자리에 보내는 공공 기업의 규모예요. */
    private static final List<String> PUBLIC_SIZES = List.of("공공기관", "공기업");
    private static final Pattern HOSPITAL = Pattern.compile("병원|의료원");
    private static final Pattern SCHOOL = Pattern.compile("대학교|학교법인");

    /**
     * 고용24 기업의 업종이에요. 비어 있으면 기업이에요.
     * 고용24는 국립대 병원과 대학도 공공기관으로 보내는데, 흔히 공공기관으로 여기지 않는 곳이라 병원과 대학으로 바꿔 둬요.
     * 연구원, 공단, 공사는 그대로 공공기관이에요.
     */
    static String boardIndustry(String name, String industry) {
        if (industry == null || industry.isBlank()) {
            return "기업";
        }
        String value = industry.strip();
        if (PUBLIC_SIZES.contains(value) && name != null) {
            if (HOSPITAL.matcher(name).find()) {
                return "병원";
            }
            if (SCHOOL.matcher(name).find()) {
                return "대학";
            }
        }
        return value;
    }

    /** 병원과 대학을 나누기 전에 공공기관으로 저장한 기업을 서버를 켤 때 한 번 고쳐요. 고칠 것이 없으면 아무것도 하지 않아요. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void relabelInstitutions() {
        int changed = 0;
        for (Company company : companyRepository.findAllByIndustryIn(PUBLIC_SIZES)) {
            String industry = boardIndustry(company.getName(), company.getIndustry());
            if (!industry.equals(company.getIndustry())) {
                company.setIndustry(industry);
                changed++;
            }
        }
        if (changed > 0) {
            log.info("[relabelInstitutions] 기업 {}곳의 업종을 병원이나 대학으로 고쳤어요", changed);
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
