package dev.hidly.javadda.contest.data.dto;

import dev.hidly.javadda.contest.data.model.ContestLinkDto;

import dev.hidly.javadda.contest.data.entity.Contest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContestResponseDto {
    private String id;
    private String title;
    private String organizer;
    private List<String> categories;
    private LocalDate startDate;
    private LocalDate deadline;
    private String imageUrl;
    private String prize;
    private List<ContestLinkDto> links;
    private LocalDateTime firstSeenAt;

    public static ContestResponseDto from(Contest contest) {
        return ContestResponseDto.builder()
                .id(contest.getId())
                .title(contest.getTitle())
                .organizer(contest.getOrganizer())
                .categories(contest.getCategories())
                .startDate(contest.getStartDate())
                .deadline(contest.getDeadline())
                .imageUrl(contest.getImageUrl())
                .prize(contest.getPrize())
                .links(contest.getLinks())
                .firstSeenAt(contest.getFirstSeenAt())
                .build();
    }
}
