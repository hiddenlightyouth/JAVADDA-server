package dev.hidly.javadda.contest.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.contest.data.dto.ContestLinkDto;
import dev.hidly.javadda.contest.data.dto.ContestResponseDto;
import dev.hidly.javadda.contest.data.entity.Contest;
import dev.hidly.javadda.contest.data.enums.ContestCategory;
import dev.hidly.javadda.contest.data.repository.ContestRepository;
import dev.hidly.javadda.contest.service.source.RawContest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ContestService {
    /** 마감이 지나고 이만큼 지나면 지워요. */
    private static final int KEEP_CLOSED_DAYS = 7;
    /** 마감을 모르는 공모전은 이만큼 어디에도 보이지 않으면 지워요. */
    private static final int KEEP_UNSEEN_DAYS = 30;

    private final ContestRepository contestRepository;

    /** 마감하지 않은 공모전을 마감이 가까운 순서로(마감을 모르면 뒤에) 돌려줘요. 분야로 거르는 것은 화면이 해요. */
    @Transactional(readOnly = true)
    public GlobalResponse<List<ContestResponseDto>> getContests() {
        return GlobalResponse.ok(contestRepository.findOpen(LocalDate.now()).stream()
                .sorted(Comparator.comparing(Contest::getDeadline, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Contest::getFirstSeenAt, Comparator.reverseOrder()))
                .map(ContestResponseDto::from)
                .toList());
    }

    @Transactional(readOnly = true)
    public boolean isEmpty() {
        return contestRepository.count() == 0;
    }

    /**
     * 읽은 공모전을 저장해요. 같은 공모전(다듬은 제목이 같은 것)은 사이트가 달라도 한 줄로 합치고,
     * 분야는 이번에 읽은 것으로 다시 정하고, 주소는 더하고, 비어 있던 칸(주최, 그림, 상금, 날짜)만 채워요. 새로 저장한 수를 돌려줘요.
     */
    @Transactional
    public int saveAll(List<RawContest> raws) {
        Map<String, List<RawContest>> byId = new LinkedHashMap<>();
        for (RawContest raw : raws) {
            if (raw.title() == null || raw.title().isBlank()) {
                continue;
            }
            byId.computeIfAbsent(idOf(raw.title()), key -> new ArrayList<>()).add(raw);
        }
        Map<String, Contest> existing = new LinkedHashMap<>();
        contestRepository.findAllById(byId.keySet()).forEach(contest -> existing.put(contest.getId(), contest));
        LocalDateTime now = LocalDateTime.now();
        int added = 0;
        List<Contest> changed = new ArrayList<>();
        for (Map.Entry<String, List<RawContest>> entry : byId.entrySet()) {
            Contest contest = existing.get(entry.getKey());
            if (contest == null) {
                RawContest first = entry.getValue().getFirst();
                contest = Contest.builder()
                        .id(entry.getKey())
                        .title(limit(first.title().strip(), 500))
                        .firstSeenAt(now)
                        .build();
                added++;
            }
            // 분야는 이번에 읽은 사이트들로 다시 정해요. 분류 규칙을 고치면 다음 모으기부터 바로 맞아요.
            contest.setCategories(new ArrayList<>());
            for (RawContest raw : entry.getValue()) {
                merge(contest, raw);
            }
            contest.setLastSeenAt(now);
            changed.add(contest);
        }
        contestRepository.saveAll(changed);
        return added;
    }

    @Transactional
    public int removeStale() {
        return contestRepository.deleteStale(LocalDate.now().minusDays(KEEP_CLOSED_DAYS), LocalDateTime.now().minusDays(KEEP_UNSEEN_DAYS));
    }

    private static void merge(Contest contest, RawContest raw) {
        Set<String> categories = new LinkedHashSet<>(contest.getCategories());
        categories.addAll(ContestCategory.classify(raw.categoryNames(), raw.title()));
        if (categories.size() > 1) {
            categories.remove(ContestCategory.ETC.id());
        }
        contest.setCategories(new ArrayList<>(categories));
        List<ContestLinkDto> links = new ArrayList<>(contest.getLinks());
        links.removeIf(link -> link.getSite().equals(raw.site()));
        links.add(new ContestLinkDto(raw.site(), raw.url()));
        contest.setLinks(links);
        if (blank(contest.getOrganizer()) && !blank(raw.organizer())) {
            contest.setOrganizer(limit(raw.organizer().strip(), 300));
        }
        if (blank(contest.getImageUrl()) && !blank(raw.imageUrl()) && raw.imageUrl().startsWith("https://")) {
            contest.setImageUrl(limit(raw.imageUrl(), 1000));
        }
        if (blank(contest.getPrize()) && !blank(raw.prize())) {
            contest.setPrize(limit(raw.prize().strip(), 200));
        }
        if (contest.getStartDate() == null) {
            contest.setStartDate(raw.startDate());
        }
        // 마감은 날짜가 정확한 사이트를 먼저 믿어요. 위비티는 D-day에서 셈한 값이라 다른 사이트에 날짜가 없을 때만 써요.
        if (raw.deadline() != null && (contest.getDeadline() == null || !"wevity".equals(raw.site()))) {
            contest.setDeadline(raw.deadline());
        }
    }

    /** 사이트마다 띄어쓰기, 괄호, 기호가 달라서 글자와 숫자만 남겨 같은 공모전을 알아봐요. "(~11/10)" 같은 꼬리는 떼요. */
    static String idOf(String title) {
        String key = title.toLowerCase(Locale.ROOT)
                .replaceAll("\\([^)]*~[^)]*\\)", "")
                .replaceAll("[^\\p{L}\\p{N}]", "");
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return "c-" + HexFormat.of().formatHex(hash, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank() || value.equals("null");
    }

    private static String limit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
