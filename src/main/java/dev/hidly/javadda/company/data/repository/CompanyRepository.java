package dev.hidly.javadda.company.data.repository;

import dev.hidly.javadda.company.data.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CompanyRepository extends JpaRepository<Company, String> {
    List<Company> findAllByOrderByDisplayOrderAsc();

    List<Company> findTop50ByCategoryIsNullOrderByDisplayOrderAsc();

    List<Company> findAllByIndustryIn(List<String> industries);
}
