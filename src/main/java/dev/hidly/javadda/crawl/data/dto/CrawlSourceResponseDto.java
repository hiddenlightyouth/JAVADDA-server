package dev.hidly.javadda.crawl.data.dto;

import dev.hidly.javadda.crawl.data.entity.CrawlSource;
import dev.hidly.javadda.crawl.data.enums.CrawlKind;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 모으는 곳 하나와 마지막 결과예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrawlSourceResponseDto {
    private Long id;
    private String companyId;
    private CrawlKind kind;
    private String target;
    private boolean enabled;
    private LocalDateTime lastRunAt;
    private int lastAdded;
    private String lastError;

    public static CrawlSourceResponseDto from(CrawlSource source) {
        return CrawlSourceResponseDto.builder()
                .id(source.getId())
                .companyId(source.getCompanyId())
                .kind(source.getKind())
                .target(source.getTarget())
                .enabled(source.isEnabled())
                .lastRunAt(source.getLastRunAt())
                .lastAdded(source.getLastAdded())
                .lastError(source.getLastError())
                .build();
    }
}
