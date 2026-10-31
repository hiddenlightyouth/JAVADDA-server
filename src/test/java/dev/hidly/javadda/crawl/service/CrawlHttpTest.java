package dev.hidly.javadda.crawl.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrawlHttpTest {
    @Test
    void 오류_기록에_인증키가_남지_않는다() {
        assertEquals("https://www.work24.go.kr/a.do?authKey=***&callTp=L",
                CrawlHttp.masked("https://www.work24.go.kr/a.do?authKey=secret-key&callTp=L"));
        assertEquals("https://opendata.alio.go.kr/x?serviceKey=***&pageNo=1",
                CrawlHttp.masked("https://opendata.alio.go.kr/x?serviceKey=secret-key&pageNo=1"));
    }

    @Test
    void 고용24_주소를_허용한다() {
        assertTrue(CrawlHttp.allowed("https://www.work24.go.kr/cm/openApi/call/wk/callOpenApiSvcInfo210L01.do"));
    }
}
