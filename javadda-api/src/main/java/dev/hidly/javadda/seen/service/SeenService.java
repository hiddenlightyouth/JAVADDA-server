package dev.hidly.javadda.seen.service;

import dev.hidly.javadda.common.response.ApiEnum;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.seen.data.dto.ReadRequestDto;
import dev.hidly.javadda.seen.data.entity.SectionVisit;
import dev.hidly.javadda.seen.data.enums.VisitSection;
import dev.hidly.javadda.seen.data.repository.ReadMarkRepository;
import dev.hidly.javadda.seen.data.repository.SectionVisitRepository;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 읽음 표시와 사이드바의 New예요. 화면이 정한 키와 화면 이름만 적고, 무엇인지는 따지지 않아요.
 * 쓰는 메서드는 READ COMMITTED로 돌려요. 같은 화면을 동시에 열면(탭 두 개 등) MariaDB의 스냅샷 격리가 REPEATABLE READ에서 바뀐 줄이라며 막아서요.
 */
@Service
@RequiredArgsConstructor
public class SeenService {
    /** 읽은 것은 최근 것부터 이만큼만 돌려줘요. */
    private static final int READ_LIMIT = 3000;

    private final ReadMarkRepository readMarkRepository;
    private final SectionVisitRepository sectionVisitRepository;
    private final AuthService authService;

    @Transactional(readOnly = true)
    public GlobalResponse<List<String>> getReads(String email) {
        User user = authService.getUserEntity(email);
        return GlobalResponse.ok(readMarkRepository.findRecentKeys(user, PageRequest.of(0, READ_LIMIT)));
    }

    /** 읽은 것으로 적어요. 이미 적은 키는 그대로 둬요. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GlobalResponse<Void> markRead(String email, ReadRequestDto readRequestDto) {
        User user = authService.getUserEntity(email);
        LocalDateTime now = LocalDateTime.now();
        new LinkedHashSet<>(readRequestDto.getKeys().stream().map(String::strip).filter(key -> !key.isEmpty()).toList())
                .forEach(key -> readMarkRepository.insertIgnore(user.getId(), key, now));
        return GlobalResponse.ok(null);
    }

    /** 화면마다 마지막으로 연 때예요. 처음 묻는 화면은 지금으로 적어서, 원래 있던 것이 모두 New로 뜨지 않아요. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GlobalResponse<Map<String, LocalDateTime>> getVisits(String email) {
        User user = authService.getUserEntity(email);
        LocalDateTime now = LocalDateTime.now();
        for (VisitSection section : VisitSection.values()) sectionVisitRepository.insertIgnore(user.getId(), section.name(), now);
        return GlobalResponse.ok(toMap(sectionVisitRepository.findAllByUser(user)));
    }

    /** 그 화면을 지금 열었다고 적어요. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GlobalResponse<Map<String, LocalDateTime>> visit(String email, String section) {
        User user = authService.getUserEntity(email);
        VisitSection target = ApiEnum.from(VisitSection.class, section);
        sectionVisitRepository.upsert(user.getId(), target.name(), LocalDateTime.now());
        return GlobalResponse.ok(toMap(sectionVisitRepository.findAllByUser(user)));
    }

    private static Map<String, LocalDateTime> toMap(Iterable<SectionVisit> visits) {
        Map<String, LocalDateTime> map = new LinkedHashMap<>();
        visits.forEach(visit -> map.put(visit.getSection().getValue(), visit.getVisitedAt()));
        return map;
    }
}
