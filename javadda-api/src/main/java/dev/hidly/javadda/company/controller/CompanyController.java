package dev.hidly.javadda.company.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.company.data.dto.CompanyResponseDto;
import dev.hidly.javadda.company.service.CompanyService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/companies")
@RequiredArgsConstructor
public class CompanyController {
    private final CompanyService companyService;

    @GetMapping
    @Operation(summary = "기업 목록 조회")
    public GlobalResponse<List<CompanyResponseDto>> getCompanies() {
        return companyService.getCompanies();
    }
}
