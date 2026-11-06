package dev.hidly.javadda.ai.service;

import dev.hidly.javadda.infra.ai.AiProperties;

import dev.hidly.javadda.crawl.service.CrawlProperties;
import dev.hidly.javadda.crawl.service.AlioProperties;
import dev.hidly.javadda.crawl.service.Work24Properties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({AiProperties.class, CrawlProperties.class, Work24Properties.class, AlioProperties.class})
public class AiConfiguration {
}
