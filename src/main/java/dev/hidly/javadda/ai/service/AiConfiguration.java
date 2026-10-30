package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.crawl.service.CrawlProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({AiProperties.class, CrawlProperties.class})
public class AiConfiguration {
}
