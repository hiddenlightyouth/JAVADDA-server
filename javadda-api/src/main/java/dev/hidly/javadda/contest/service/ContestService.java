package dev.hidly.javadda.contest.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.contest.data.dto.ContestResponseDto;
import dev.hidly.javadda.contest.data.entity.Contest;
import dev.hidly.javadda.contest.data.repository.ContestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ContestService {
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
}
