package dev.hidly.javadda.crawl.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 공공기관 채용정보 API(청년 일자리 올인원, opendata.alio.go.kr) 설정이에요.
 *
 * @param apiKey 서비스 키. 비어 있으면 공공기관 공고를 모으지 않아요
 */
@ConfigurationProperties(prefix = "alio")
public record AlioProperties(String apiKey) {
}
