package dev.hidly.javadda.crawl.service.source;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/** 채용 페이지마다 다른 날짜 글자를 한국 시각으로 읽어요. 읽지 못하거나 9999년 같은 "기한 없음"이면 null이에요. */
public final class CrawlDates {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final List<DateTimeFormatter> LOCAL = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm"));

    private CrawlDates() {
    }

    public static LocalDateTime parse(String value) {
        if (value == null || value.isBlank() || value.equals("null")) {
            return null;
        }
        String text = value.strip();
        LocalDateTime parsed = null;
        try {
            parsed = OffsetDateTime.parse(text).atZoneSameInstant(SEOUL).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            for (DateTimeFormatter format : LOCAL) {
                try {
                    parsed = LocalDateTime.parse(text, format);
                    break;
                } catch (DateTimeParseException ignoredToo) {
                    // 다음 모양으로 읽어 봐요.
                }
            }
            if (parsed == null) {
                try {
                    parsed = text.length() == 8 && text.chars().allMatch(Character::isDigit)
                            ? LocalDate.parse(text, DateTimeFormatter.BASIC_ISO_DATE).atTime(23, 59)
                            : LocalDate.parse(text.substring(0, Math.min(10, text.length()))).atTime(23, 59);
                } catch (DateTimeParseException | StringIndexOutOfBoundsException e) {
                    return null;
                }
            }
        }
        return parsed.getYear() >= 2900 ? null : parsed;
    }

    /** RSS의 pubDate(RFC 1123)도 읽어요. */
    public static LocalDateTime parseFeed(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ZonedDateTime.parse(value.strip(), DateTimeFormatter.RFC_1123_DATE_TIME).withZoneSameInstant(SEOUL).toLocalDateTime();
        } catch (DateTimeParseException e) {
            return parse(value);
        }
    }
}
