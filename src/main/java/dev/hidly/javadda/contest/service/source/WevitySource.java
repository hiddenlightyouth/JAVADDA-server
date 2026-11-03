package dev.hidly.javadda.contest.service.source;

import dev.hidly.javadda.crawl.service.CrawlHttp;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 위비티예요. 공모전 목록 HTML을 한 쪽(15개)씩 읽어요. 마감일은 적혀 있지 않고 "D-28"만 있어서 오늘에서 셈해요.
 * 마감된 줄은 건너뛰어요. 목록 모양이 바뀌면 ROW 규칙만 고쳐요.
 */
@Component
@RequiredArgsConstructor
public class WevitySource implements ContestSource {
    private static final String LIST = "https://www.wevity.com/?c=find&s=1&gp=";
    private static final int MAX_PAGES = 30;
    private static final Pattern ROW = Pattern.compile(
            "(?s)<div class=\"tit\">\\s*<a href=\"[^\"]*ix=(\\d+)\">(.*?)</a>\\s*<div class=\"sub-tit\">(.*?)</div>"
                    + ".*?<div class=\"organ\">(.*?)</div>\\s*<div class=\"day\">(.*?)</div>");
    private static final Pattern DDAY = Pattern.compile("D-(\\d+|day)", Pattern.CASE_INSENSITIVE);
    private static final Pattern TAG = Pattern.compile("<[^>]+>");

    private final CrawlHttp http;

    @Override
    public String site() {
        return "wevity";
    }

    @Override
    public List<RawContest> list(Runnable pause) {
        List<RawContest> contests = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int page = 1; page <= MAX_PAGES; page++) {
            if (page > 1) {
                pause.run();
            }
            Matcher row = ROW.matcher(http.getHtml(LIST + page));
            int found = 0;
            while (row.find()) {
                found++;
                String day = row.group(5);
                if (day.contains("마감") && !day.contains("임박")) {
                    continue;
                }
                Matcher dday = DDAY.matcher(day);
                LocalDate deadline = !dday.find() ? null
                        : dday.group(1).equalsIgnoreCase("day") ? today : today.plusDays(Long.parseLong(dday.group(1)));
                // 제목 뒤의 SPECIAL, IDEA 같은 표시는 span이라 떼요.
                String title = text(row.group(2).replaceAll("(?s)<span.*?</span>", ""));
                String fields = text(row.group(3)).replaceFirst("^분야\\s*:\\s*", "");
                contests.add(new RawContest(site(),
                        "https://www.wevity.com/?c=find&s=1&gbn=view&ix=" + row.group(1),
                        title,
                        text(row.group(4)),
                        fields.isBlank() ? List.of() : Arrays.stream(fields.split(",")).map(String::strip).toList(),
                        null,
                        deadline,
                        null,
                        null));
            }
            if (found == 0) {
                break;
            }
        }
        return contests;
    }

    private static String text(String html) {
        return TAG.matcher(html).replaceAll(" ")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
                .replaceAll("\\s+", " ").strip();
    }
}
