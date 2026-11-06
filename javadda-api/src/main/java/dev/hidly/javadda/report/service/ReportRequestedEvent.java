package dev.hidly.javadda.report.service;

/** pending 리포트를 저장한 뒤에 내는 이벤트예요. 트랜잭션이 끝나면 ReportGenerator가 받아서 계산해요. */
public record ReportRequestedEvent(Long reportId) {
}
