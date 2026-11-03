package dev.hidly.javadda.contest.service.source;

import dev.hidly.javadda.crawl.service.CrawlHttp;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 씽굿(thinkcontest.com)이에요. 화면이 쓰는 목록 JSON을 접수 중(ING, 마감 임박 포함)으로 걸러 한 쪽에 10개씩 읽어요. */
@Component
@RequiredArgsConstructor
public class ThinkgoodSource implements ContestSource {
    private static final String API = "https://www.thinkcontest.com/thinkgood/user/contest/subList.do";
    private static final int MAX_PAGES = 60;

    private final CrawlHttp http;

    @Override
    public String site() {
        return "thinkgood";
    }

    @Override
    public List<RawContest> list(Runnable pause) {
        List<RawContest> contests = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            if (page > 1) {
                pause.run();
            }
            String body = http.objectMapper().createObjectNode()
                    .put("currentPageNo", page)
                    .put("searchStatus", "Y")
                    .put("searchProcess", "ING")
                    .toString();
            JsonNode root = http.objectMapper().readTree(http.post(API, "application/json", body, "application/json"));
            JsonNode items = root.path("listJsonData");
            if (!items.isArray() || items.isEmpty()) {
                break;
            }
            for (JsonNode item : items) {
                String pk = item.path("contest_pk").asString("");
                String fields = item.path("contest_field_nm").asString("");
                contests.add(new RawContest(site(),
                        "https://www.thinkcontest.com/thinkgood/user/contest/view.do?contest_pk=" + pk,
                        item.path("program_nm").asString(""),
                        item.path("host_company").asString(null),
                        fields.isBlank() ? List.of() : Arrays.stream(fields.split(",")).map(String::strip).toList(),
                        dateOf(item.path("accept_dt").asString("")),
                        dateOf(item.path("finish_dt").asString("")),
                        posterOf(item),
                        item.path("prize_money").asString(null)));
            }
            int total = root.path("totalcnt").asInt(0);
            if (items.size() < 10 || (total > 0 && page * 10 >= total)) {
                break;
            }
        }
        return contests;
    }

    /** 포스터 주소예요. 목록에 파일 자리(poster_path)와 이름(poster_name)이 따로 와서, 씽굿 화면이 쓰는 그림 주소로 이어요. 없으면 null이에요. */
    private static String posterOf(JsonNode item) {
        String path = item.path("poster_path").asString("");
        String name = item.path("poster_name").asString("");
        if (path.isBlank() || !name.matches("[A-Za-z0-9._-]+")) {
            return null;
        }
        return "https://www.thinkcontest.com/thinkgood/common/display.do?filepath="
                + URLEncoder.encode(path, StandardCharsets.UTF_8).replace("%2F", "/") + "&filename=" + name;
    }

    /** "2026-11-30 23:59:00.0"의 날짜만 읽어요. */
    private static LocalDate dateOf(String text) {
        try {
            return text.length() < 10 ? null : LocalDate.parse(text.substring(0, 10));
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
