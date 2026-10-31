package dev.hidly.javadda.crawl.service.source;

import dev.hidly.javadda.crawl.service.CrawlException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Work24SourceTest {
    private static final String LIST = """
            <?xml version="1.0" encoding="UTF-8"?>
            <wantedRoot><total>2</total><startPage>1</startPage><display>100</display>
              <wanted>
                <wantedAuthNo>K151112510300011</wantedAuthNo><company>(주)가나다소프트</company><busino>1234567890</busino>
                <indTpNm>응용 소프트웨어 개발 및 공급업</indTpNm><title>백엔드 개발자 신입 채용</title><region>서울 강남구</region>
                <holidayTpNm>주5일근무</holidayTpNm><minEdubg>대졸(4년)</minEdubg><career>신입</career>
                <regDt>25-10-30</regDt><closeDt>25-11-30</closeDt>
                <wantedInfoUrl>https://www.work24.go.kr/wk/a/b/1500/empDetailAuthView.do?wantedAuthNo=K151112510300011</wantedInfoUrl>
              </wanted>
              <wanted>
                <wantedAuthNo>K2</wantedAuthNo><company>경력회사</company><title>시니어 개발자</title><career>경력(60개월 이상)</career>
              </wanted>
            </wantedRoot>
            """;

    @Test
    void 목록에서_공고와_기업을_읽고_경력_공고는_거른다() {
        List<RawPosting> postings = Work24Source.parseList(LIST);
        assertEquals(1, postings.size());
        RawPosting posting = postings.get(0);
        assertEquals("K151112510300011", posting.externalId());
        assertEquals("백엔드 개발자 신입 채용", posting.title());
        assertEquals("서울 강남구", posting.location());
        assertEquals("(주)가나다소프트", posting.employer().name());
        assertEquals("1234567890", posting.employer().key());
        assertEquals(LocalDate.of(2025, 10, 30), posting.postedAt().toLocalDate());
        assertEquals(LocalDate.of(2025, 11, 30), posting.deadline().toLocalDate());
        assertTrue(posting.detail().contains("경력: 신입"));
    }

    @Test
    void 인증키_오류는_예외로_알린다() {
        String xml = "<?xml version='1.0' encoding='UTF-8'?><GO24><error>신청하신 OpenApi 서비스가 존재하지 않습니다</error></GO24>";
        assertThrows(CrawlException.class, () -> Work24Source.parseList(xml));
    }

    @Test
    void 본문은_항목과_상관없이_글자를_모은다() {
        String xml = "<wantedDtl><wantedInfo><jobCont><![CDATA[Spring Boot 개발]]></jobCont><keyword>Java</keyword></wantedInfo></wantedDtl>";
        assertEquals("Spring Boot 개발\nJava", Work24Source.parseDetail(xml));
    }

    @Test
    void 공채속보_목록을_읽는다() {
        String xml = """
                <dhsOpenEmpInfoList><total>1</total><startPage>1</startPage><display>100</display>
                  <dhsOpenEmpInfo><empSeqno>183401</empSeqno><empWantedTitle>2026년 신입사원 채용</empWantedTitle><empBusiNm>아이엠증권</empBusiNm>
                  <coClcdNm>중견기업</coClcdNm><empWantedStdt>20261026</empWantedStdt><empWantedEndt>20261108</empWantedEndt>
                  <empWantedHomepgDetail>https://example.com/jobs/1</empWantedHomepgDetail></dhsOpenEmpInfo>
                </dhsOpenEmpInfoList>
                """;
        RawPosting posting = Work24Source.parseOpenList(xml).get(0);
        assertEquals("open-183401", posting.externalId());
        assertEquals("아이엠증권", posting.employer().name());
        assertEquals("https://example.com/jobs/1", posting.url());
        assertEquals(LocalDate.of(2026, 11, 8), posting.deadline().toLocalDate());
    }

    @Test
    void 공채속보는_직종이나_모집_직무가_개발일_때만_본문을_돌려준다() {
        String it = "<dhsOpenEmpInfoDetailRoot><empRecrList><empRecrListInfo><empRecrNm>IT</empRecrNm><jobCont>전산 시스템 개발</jobCont></empRecrListInfo></empRecrList></dhsOpenEmpInfoDetailRoot>";
        String software = "<dhsOpenEmpInfoDetailRoot><empJobsList><empJobsListInfo><jobsCdKorNm>소프트웨어</jobsCdKorNm></empJobsListInfo></empJobsList></dhsOpenEmpInfoDetailRoot>";
        String sales = "<dhsOpenEmpInfoDetailRoot><empRecrList><empRecrListInfo><empRecrNm>수출영업</empRecrNm><jobCont>해외 영업</jobCont></empRecrListInfo></empRecrList><empJobsList><empJobsListInfo><jobsCdKorNm>영업 기획</jobsCdKorNm></empJobsListInfo></empJobsList></dhsOpenEmpInfoDetailRoot>";
        assertTrue(Work24Source.parseOpenDetail(it).contains("전산 시스템 개발"));
        assertTrue(Work24Source.parseOpenDetail(software).contains("소프트웨어"));
        assertEquals("", Work24Source.parseOpenDetail(sales));
    }

    @Test
    void 경력은_3년까지만_받는다() {
        assertFalse(Work24Source.tooSenior("신입"));
        assertFalse(Work24Source.tooSenior("관계없음"));
        assertFalse(Work24Source.tooSenior("경력(24개월 이상)"));
        assertTrue(Work24Source.tooSenior("경력(48개월 이상)"));
        assertTrue(Work24Source.tooSenior("경력 5년 이상"));
    }

    @Test
    void 날짜_모양을_읽고_없으면_null이다() {
        assertEquals(LocalDate.of(2026, 1, 15), Work24Source.date("채용시까지 26-01-15").toLocalDate());
        assertEquals(LocalDate.of(2026, 1, 15), Work24Source.date("2026-01-15").toLocalDate());
        assertEquals(LocalDate.of(2026, 11, 8), Work24Source.date("20261108").toLocalDate());
        assertNull(Work24Source.date("채용시까지"));
        assertNull(Work24Source.date(""));
    }
}
