package dev.hidly.javadda.openapi.service;

import dev.hidly.javadda.common.response.ErrorCode;
import dev.hidly.javadda.common.response.GlobalException;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.contest.data.enums.ContestCategory;
import dev.hidly.javadda.contest.data.repository.ContestRepository;
import dev.hidly.javadda.openapi.dto.PublicDtos.Contest;
import dev.hidly.javadda.openapi.dto.PublicDtos.ContestCategoryCount;
import dev.hidly.javadda.openapi.dto.PublicDtos.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 공개 API의 공모전이에요. 마감하지 않은 전체, 지금 접수 중, 접수 예정, 마감 임박, 날짜별 새 공모전, 분야별 수로 나눠 보여줘요.
 * 날짜는 모두 서버의 오늘(한국 시각)을 기준으로 해요.
 */
@Service
@Transactional(readOnly = true)
public class PublicContestService {
    /** 마감 임박에서 고를 수 있는 가장 긴 날 수 */
    public static final int MAX_CLOSING_DAYS = 90;
    /** 새 공모전을 한 번에 찾을 수 있는 가장 긴 기간(날) */
    public static final int MAX_NEW_RANGE_DAYS = 31;

    private static final Comparator<dev.hidly.javadda.contest.data.entity.Contest> BY_DEADLINE =
            Comparator.comparing(dev.hidly.javadda.contest.data.entity.Contest::getDeadline, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(dev.hidly.javadda.contest.data.entity.Contest::getFirstSeenAt, Comparator.reverseOrder());
    private static final Comparator<dev.hidly.javadda.contest.data.entity.Contest> BY_RECENT =
            Comparator.comparing(dev.hidly.javadda.contest.data.entity.Contest::getFirstSeenAt, Comparator.reverseOrder())
                    .thenComparing(dev.hidly.javadda.contest.data.entity.Contest::getId);
    private static final Comparator<dev.hidly.javadda.contest.data.entity.Contest> BY_START =
            Comparator.comparing(dev.hidly.javadda.contest.data.entity.Contest::getStartDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(BY_DEADLINE);

    private final ContestRepository contests;

    public PublicContestService(ContestRepository contests) {
        this.contests = contests;
    }

    /** 마감하지 않은 공모전 전체예요. status로 접수 중(open)이나 접수 예정(upcoming)만 고를 수 있어요. */
    public Page<Contest> contests(String query, String category, String status, String sort, int page, int size) {
        checkPage(page, size);
        LocalDate today = LocalDate.now();
        Predicate<dev.hidly.javadda.contest.data.entity.Contest> byStatus = switch (lower(status, "all")) {
            case "all" -> c -> true;
            case "open" -> c -> isOpen(c, today);
            case "upcoming" -> c -> isUpcoming(c, today);
            default -> throw new InvalidParameterException();
        };
        return list(contests.findOpen(today).stream().filter(byStatus), query, category, order(sort), today, page, size);
    }

    /** 지금 접수할 수 있는 공모전이에요. 접수 시작일이 지났거나 모르고, 마감하지 않은 것이에요. */
    public Page<Contest> open(String query, String category, String sort, int page, int size) {
        return contests(query, category, "open", sort, page, size);
    }

    /** 아직 접수를 시작하지 않은 공모전이에요. 접수 시작이 가까운 순서예요. */
    public Page<Contest> upcoming(String query, String category, int page, int size) {
        checkPage(page, size);
        LocalDate today = LocalDate.now();
        return list(contests.findOpen(today).stream().filter(c -> isUpcoming(c, today)), query, category, BY_START, today, page, size);
    }

    /** 오늘부터 days일 뒤까지 마감하는 공모전이에요. 0이면 오늘 마감이에요. 마감이 가까운 순서예요. */
    public Page<Contest> closing(int days, String query, String category, int page, int size) {
        checkPage(page, size);
        if (days < 0 || days > MAX_CLOSING_DAYS) throw new InvalidParameterException();
        LocalDate today = LocalDate.now();
        LocalDate until = today.plusDays(days);
        return list(contests.findOpen(today).stream().filter(c -> c.getDeadline() != null && !c.getDeadline().isAfter(until)),
                query, category, BY_DEADLINE, today, page, size);
    }

    /**
     * 그날(또는 from부터 to까지) 처음 모은 공모전이에요. 날짜를 주지 않으면 오늘이에요.
     * 마감한 공모전도 서버가 지우기 전(마감 뒤 7일)까지는 나오고, status가 closed예요. 최근에 모은 순서예요.
     */
    public Page<Contest> added(LocalDate date, LocalDate from, LocalDate to, String category, int page, int size) {
        checkPage(page, size);
        LocalDate today = LocalDate.now();
        if (date != null && (from != null || to != null)) throw new InvalidParameterException();
        LocalDate start = date != null ? date : from != null ? from : to != null ? to : today;
        LocalDate end = date != null ? date : to != null ? to : today;
        if (end.isBefore(start) || ChronoUnit.DAYS.between(start, end) >= MAX_NEW_RANGE_DAYS) throw new InvalidParameterException();
        return list(contests.findAll().stream().filter(c -> {
            LocalDate seen = c.getFirstSeenAt().toLocalDate();
            return !seen.isBefore(start) && !seen.isAfter(end);
        }), null, category, BY_RECENT, today, page, size);
    }

    public Contest contest(String id) {
        return contests.findById(id).map(c -> contest(c, LocalDate.now()))
                .orElseThrow(() -> new GlobalException(ErrorCode.DATA_NOT_FOUND) {});
    }

    /** 마감하지 않은 공모전을 분야마다 센 수예요. 한 공모전이 여러 분야면 분야마다 한 번씩 세요. 분야 순서는 늘 같아요. */
    public List<ContestCategoryCount> categories() {
        LocalDate today = LocalDate.now();
        List<dev.hidly.javadda.contest.data.entity.Contest> open = contests.findOpen(today);
        Map<String, Long> counts = open.stream().flatMap(c -> c.getCategories().stream())
                .collect(Collectors.groupingBy(id -> id, Collectors.counting()));
        Map<String, Long> openNow = open.stream().filter(c -> isOpen(c, today)).flatMap(c -> c.getCategories().stream())
                .collect(Collectors.groupingBy(id -> id, Collectors.counting()));
        return Arrays.stream(ContestCategory.values())
                .map(c -> new ContestCategoryCount(c.id(), counts.getOrDefault(c.id(), 0L), openNow.getOrDefault(c.id(), 0L)))
                .toList();
    }

    private Page<Contest> list(java.util.stream.Stream<dev.hidly.javadda.contest.data.entity.Contest> stream, String query, String category,
                               Comparator<dev.hidly.javadda.contest.data.entity.Contest> order, LocalDate today, int page, int size) {
        String categoryFilter = categoryOf(category);
        String keyword = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        List<Contest> all = stream
                .filter(c -> categoryFilter == null || c.getCategories().contains(categoryFilter))
                .filter(c -> keyword.isEmpty() || haystack(c).contains(keyword))
                .sorted(order)
                .map(c -> contest(c, today))
                .toList();
        return Page.of(all, page, size);
    }

    private static Comparator<dev.hidly.javadda.contest.data.entity.Contest> order(String sort) {
        return switch (lower(sort, "deadline")) {
            case "deadline" -> BY_DEADLINE;
            case "recent" -> BY_RECENT;
            default -> throw new InvalidParameterException();
        };
    }

    private static String categoryOf(String category) {
        if (category == null || category.isBlank()) return null;
        String id = category.strip().toLowerCase(Locale.ROOT);
        if (Arrays.stream(ContestCategory.values()).noneMatch(c -> c.id().equals(id))) throw new InvalidParameterException();
        return id;
    }

    private static boolean isUpcoming(dev.hidly.javadda.contest.data.entity.Contest c, LocalDate today) {
        return c.getStartDate() != null && c.getStartDate().isAfter(today);
    }

    private static boolean isOpen(dev.hidly.javadda.contest.data.entity.Contest c, LocalDate today) {
        return !isUpcoming(c, today) && (c.getDeadline() == null || !c.getDeadline().isBefore(today));
    }

    private static Contest contest(dev.hidly.javadda.contest.data.entity.Contest c, LocalDate today) {
        String status = c.getDeadline() != null && c.getDeadline().isBefore(today) ? "closed" : isUpcoming(c, today) ? "upcoming" : "open";
        Integer daysLeft = c.getDeadline() == null ? null : (int) ChronoUnit.DAYS.between(today, c.getDeadline());
        return new Contest(c.getId(), c.getTitle(), c.getOrganizer(), c.getCategories(), c.getStartDate(), c.getDeadline(), daysLeft, status,
                c.getImageUrl(), c.getPrize(), c.getLinks(), c.getFirstSeenAt());
    }

    private static String haystack(dev.hidly.javadda.contest.data.entity.Contest c) {
        return (c.getTitle() + " " + (c.getOrganizer() == null ? "" : c.getOrganizer())).toLowerCase(Locale.ROOT);
    }

    private static String lower(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip().toLowerCase(Locale.ROOT);
    }

    private static void checkPage(int page, int size) {
        if (page < 0 || page > 100000 || size < 1 || size > PublicApiService.MAX_SIZE) throw new InvalidParameterException();
    }
}
