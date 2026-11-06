package dev.hidly.javadda.github.data.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 연결한 계정으로 볼 수 있는 레포 하나예요. 이력서 만들기에서 고르는 목록에 써요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GithubRepoResponseDto {
    /** 소유자/레포 */
    private String fullName;
    private String name;
    private String owner;
    private String description;
    /** 가장 많이 쓴 언어 */
    private String language;
    private boolean privateRepo;
    private boolean fork;
    private boolean archived;
    private int stars;
    /** 마지막으로 푸시한 때(GitHub의 ISO 시각) */
    private String pushedAt;
    private String url;
}
