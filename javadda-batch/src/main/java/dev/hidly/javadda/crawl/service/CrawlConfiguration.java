package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.crawl.signal.CrawlTarget;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

/** 모으기 설정을 읽고, crawl.on-startup이면 배치를 띄운 뒤 한 번 모아요. */
@Configuration
@EnableConfigurationProperties({CrawlProperties.class, Work24Properties.class, AlioProperties.class})
@RequiredArgsConstructor
public class CrawlConfiguration {
    private final CrawlService crawlService;
    private final CrawlProperties properties;

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    public ApplicationRunner crawlOnStartup() {
        return (ApplicationArguments args) -> {
            if (properties.onStartup()) {
                crawlService.runAsync(CrawlTarget.ALL);
            } else if (properties.enabled()) {
                // 모으지 않고 띄워도 아직 분류하지 않은 기업은 정하고, 블로그 총정리가 없으면 써요.
                crawlService.runAsync(CrawlTarget.COMPANIES);
            }
        };
    }
}
