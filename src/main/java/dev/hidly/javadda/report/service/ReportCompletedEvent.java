package dev.hidly.javadda.report.service;

/**
 * 리포트를 다 만들었을 때 내는 이벤트예요. 서류 검증과 예상 질문을 뒤에서 미리 만들어 두는 곳이 받아요.
 *
 * @param aiModel 리포트를 쓴 AI 모델. 규칙으로만 만들었으면 null이고, 그때는 미리 만들지 않아요.
 */
public record ReportCompletedEvent(Long reportId, String email, String aiModel) {
}
