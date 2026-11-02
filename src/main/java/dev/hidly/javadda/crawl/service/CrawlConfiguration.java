package dev.hidly.javadda.crawl.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 정해진 시각에 모으기를 켜고, crawl.on-startup이면 시드를 넣은 뒤에 한 번 모아요. */
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class CrawlConfiguration {
    private final CrawlService crawlService;
    private final CrawlProperties properties;

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    public ApplicationRunner crawlOnStartup() {
        return (ApplicationArguments args) -> {
            if (properties.onStartup()) {
                crawlService.runAsync(CrawlService.Target.ALL);
            } else if (properties.enabled()) {
                // 모으지 않고 띄워도 아직 분류하지 않은 기업은 정하고, 블로그 총정리가 없으면 써요.
                crawlService.runAsync(CrawlService.Target.COMPANIES);
            }
        };
    }
}
