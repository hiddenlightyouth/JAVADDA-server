package dev.hidly.javadda.contest.data.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 공모전을 올린 사이트 하나와 그 사이트의 공고 주소예요. 같은 공모전이 여러 사이트에 있으면 여럿이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContestLinkDto {
    /** linkareer, campuspick, wevity, thinkgood */
    private String site;
    private String url;
}
