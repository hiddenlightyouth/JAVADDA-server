package dev.hidly.javadda.blog.data.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 총정리의 역량 하나예요. AI가 고른 역량과 까닭에, 서버가 센 열린 공고 수를 붙여요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutlookSkillDto {
    /** 스킬 사전의 표기 */
    private String skill;
    /** 왜 필요한지 한 문장 */
    private String reason;
    /** 이 역량을 필수나 우대로 적은 열린 공고 수 */
    private int postings;
}
