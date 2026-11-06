package dev.hidly.javadda.blog.data.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 총정리의 주제 하나예요. AI가 쓴 고민과 준비에, 서버가 글에서 센 기업과 늘고 있는지를 붙여요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutlookThemeDto {
    /** ai-agent 같은 주제 아이디 */
    private String theme;
    /** 기업들이 이 주제로 무엇을 고민하는지 한두 문장 */
    private String concern;
    /** 취업 준비생이 지금 해 볼 준비 한 문장 */
    private String prepare;
    /** 최근 넉 달에 이 주제로 글을 쓴 기업 아이디 */
    private List<String> companies;
    /** 최근 두 달의 글이 그 전 두 달보다 많으면 true */
    private boolean rising;
}
