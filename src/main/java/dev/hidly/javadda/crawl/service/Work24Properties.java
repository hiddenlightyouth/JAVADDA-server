package dev.hidly.javadda.crawl.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 고용24 채용정보 Open API 설정이에요.
 *
 * @param apiKey          인증키. 비어 있으면 고용24 공고를 모으지 않아요
 * @param keywords        찾을 낱말. 낱말마다 따로 찾아서 합치고, 비어 있으면 낱말 없이 최신 공고를 읽어요
 * @param pages           낱말마다 읽을 쪽 수(한 쪽에 100개)
 * @param maxNewPostings  한 번에 새로 읽을 공고 수. AI 비용을 묶어요
 * @param maxOpenDays     마감일이 없는 공고를 올린 뒤 이만큼 지나면 닫아요
 */
@ConfigurationProperties(prefix = "work24")
public record Work24Properties(String apiKey, List<String> keywords, int pages, int maxNewPostings, int maxOpenDays) {
}
