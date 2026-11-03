package dev.hidly.javadda.contest.service.source;

import java.util.List;

/** 공모전 사이트 하나예요. 접수 중이거나 접수 예정인 공모전을 목록에서 읽어요. 상세 페이지는 읽지 않아요. */
public interface ContestSource {
    /** linkareer 같은 사이트 아이디 */
    String site();

    /** pause는 같은 사이트에 다음 쪽을 부르기 전에 쉬어요. */
    List<RawContest> list(Runnable pause);
}
