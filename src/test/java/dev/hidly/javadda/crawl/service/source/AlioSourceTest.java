package dev.hidly.javadda.crawl.service.source;

import dev.hidly.javadda.crawl.service.CrawlException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AlioSourceTest {
    private final ObjectMapper mapper = new ObjectMapper();

    private JsonNode body(String item) {
        return mapper.readTree("{\"resultCode\":200,\"resultMsg\":\"성공\",\"totalCount\":1,\"result\":[" + item + "]}");
    }

    @Test
    void 공공기관_공고를_읽는다() {
        RawPosting posting = AlioSource.parseList(body("""
                {"recrutPblntSn":123,"instNm":"한국산업기술진흥원","recrutPbancTtl":"2026년 하반기 공개채용","srcUrl":"https://example.go.kr/1",
                 "pbancBgngYmd":"20261026","pbancEndYmd":"20261108","ncsCdNmLst":"정보통신","workRgnNmLst":"서울특별시","recrutSeNm":"신입"}
                """)).get(0);
        assertEquals("123", posting.externalId());
        assertEquals("한국산업기술진흥원", posting.employer().name());
        assertEquals(LocalDate.of(2026, 11, 8), posting.deadline().toLocalDate());
    }

    @Test
    void 원문_주소가_없으면_공공기관_채용_목록으로_보낸다() {
        assertEquals("https://example.go.kr/1", AlioSource.urlOf("https://example.go.kr/1"));
        assertEquals("https://job.alio.go.kr/recruit.do", AlioSource.urlOf("해당없음"));
    }

    @Test
    void 오류_응답은_예외로_알린다() {
        JsonNode error = mapper.readTree("{\"resultCode\":500,\"resultMsg\":\"오류\"}");
        assertThrows(CrawlException.class, () -> AlioSource.parseList(error));
    }
}
