package dev.hidly.javadda.posting.data.dto;

import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.posting.data.enums.PostingSource;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostingResponseDto {
    private String id;
    private String companyId;
    private String title;
    private JobFamily family;
    private CareerLevel career;
    private String location;
    private LocalDateTime postedAt;
    private LocalDateTime deadline;
    private List<String> required;
    private List<String> preferred;
    private String summary;
    private PostingSource source;
    private String url;
    /** 대표 이력서와의 적합도(0에서 100). 로그인하지 않았거나 대표 이력서가 없으면 null이에요. */
    private Integer fitScore;

    public static PostingResponseDto of(JobPosting posting, Integer fitScore) {
        return PostingResponseDto.builder()
                .id(posting.getId())
                .companyId(posting.getCompany().getId())
                .title(posting.getTitle())
                .family(posting.getFamily())
                .career(posting.getCareer())
                .location(posting.getLocation())
                .postedAt(posting.getPostedAt())
                .deadline(posting.getDeadline())
                .required(posting.getRequired())
                .preferred(posting.getPreferred())
                .summary(posting.getSummary())
                .source(posting.getSource())
                .url(posting.getUrl())
                .fitScore(fitScore)
                .build();
    }
}
