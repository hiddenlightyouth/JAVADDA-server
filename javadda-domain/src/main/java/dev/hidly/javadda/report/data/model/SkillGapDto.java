package dev.hidly.javadda.report.data.model;

import dev.hidly.javadda.report.data.enums.GapKind;
import dev.hidly.javadda.report.data.enums.Requirement;
import dev.hidly.javadda.skill.data.model.CourseResponseDto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 갭 하나예요. 부족(missing), 보완(partial), 강점(strength)으로 나눠요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillGapDto {
    private String skill;
    private GapKind kind;
    private Requirement requirement;
    /** 같은 직군 공고 중 이 스킬을 적은 비율(0에서 1) */
    private double share;
    /** 지난 6개월 사이 시장 요구의 변화(퍼센트 포인트) */
    private int marketChange;
    /** 이렇게 판단한 근거 */
    private String reason;
    /** 서류에서 찾은 근거 한 줄. 부족이면 없어요. */
    private String evidence;
    /** 보완 방법. 부족과 보완에만 있어요. */
    private List<String> actionPlan;
    /** 보완에 걸리는 주 수 */
    private int estimatedWeeks;
    /** 보완하면 오를 적합도 점수 */
    private int scoreGain;
    private List<CourseResponseDto> courses;
    /** 강점일 때 면접에서 어필할 포인트 */
    private List<String> appealPoints;
    /** 강점일 때 주의할 점 */
    private String caution;
    private List<ExpectedQuestionDto> expectedQuestions;
}
