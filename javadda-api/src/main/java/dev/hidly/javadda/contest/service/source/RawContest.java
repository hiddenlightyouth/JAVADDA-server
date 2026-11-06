package dev.hidly.javadda.contest.service.source;

import java.time.LocalDate;
import java.util.List;

/** 공모전 사이트 목록에서 읽은 공모전 하나예요. categoryNames는 그 사이트의 분야 이름 그대로예요. */
public record RawContest(String site, String url, String title, String organizer, List<String> categoryNames,
                         LocalDate startDate, LocalDate deadline, String imageUrl, String prize) {
}
