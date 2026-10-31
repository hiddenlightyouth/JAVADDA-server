package dev.hidly.javadda.crawl.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 공공기관 채용정보 API(청년 일자리 올인원, opendata.alio.go.kr) 설정이에요.
 *
 * @param apiKey        청년 일자리 올인원의 인증키
 * @param dataGoKrApiKey 공공데이터포털의 같은 자료 인증키. 위 주소가 실패하면 대신 불러요
 */
@ConfigurationProperties(prefix = "alio")
public record AlioProperties(String apiKey, String dataGoKrApiKey) {
}
