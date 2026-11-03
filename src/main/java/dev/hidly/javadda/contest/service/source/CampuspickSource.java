package dev.hidly.javadda.contest.service.source;

import dev.hidly.javadda.crawl.service.CrawlHttp;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 캠퍼스픽이에요. 화면이 쓰는 목록 API(target 1이 공모전)를 마감 임박순으로 읽고, 마감한 것만 남은 쪽에서 멈춰요. 분야는 번호로 와요. */
@Component
@RequiredArgsConstructor
public class CampuspickSource implements ContestSource {
    private static final String API = "https://api2.campuspick.com/find/activity/list";
    private static final int LIMIT = 50;
    private static final int MAX_PAGES = 20;
    private static final Map<Integer, String> CATEGORIES = Map.of(
            101, "기획/아이디어", 102, "브랜드/네이밍", 103, "광고/마케팅", 104, "사진/영상/UCC", 105, "디자인",
            106, "예체능", 107, "문학/수기/시나리오", 108, "IT/소프트웨어/게임", 109, "기타");

    private final CrawlHttp http;

    @Override
    public String site() {
        return "campuspick";
    }

    @Override
    public List<RawContest> list(Runnable pause) {
        List<RawContest> contests = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int page = 0; page < MAX_PAGES; page++) {
            if (page > 0) {
                pause.run();
            }
            String body = "target=1&limit=" + LIMIT + "&offset=" + (page * LIMIT) + "&sort=deadline";
            JsonNode items = http.objectMapper()
                    .readTree(http.post(API, "application/x-www-form-urlencoded", body, "application/json"))
                    .path("result").path("activities");
            if (!items.isArray() || items.isEmpty()) {
                break;
            }
            int open = 0;
            for (JsonNode item : items) {
                LocalDate deadline = dateOf(item.path("endDate").asString(""));
                if (deadline != null && deadline.isBefore(today)) {
                    continue;
                }
                open++;
                List<String> names = new ArrayList<>();
                item.path("categories").forEach(id -> {
                    String name = CATEGORIES.get(id.asInt());
                    if (name != null) {
                        names.add(name);
                    }
                });
                contests.add(new RawContest(site(),
                        "https://www.campuspick.com/contest/view?id=" + item.path("id").asString(""),
                        item.path("title").asString(""),
                        item.path("company").asString(null),
                        names,
                        null,
                        deadline,
                        item.path("image").asString(null),
                        null));
            }
            if (items.size() < LIMIT || open == 0) {
                break;
            }
        }
        return contests;
    }

    private static LocalDate dateOf(String text) {
        try {
            return text.isBlank() ? null : LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
