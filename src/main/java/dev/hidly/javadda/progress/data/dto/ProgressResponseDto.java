package dev.hidly.javadda.progress.data.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 오래 걸리는 일(AI 분석)이 얼마나 됐는지예요.
 *
 * @see dev.hidly.javadda.progress.service.Progress 단계 이름(stage)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProgressResponseDto {
    /** 0부터 100까지 */
    private int progress;
    /** 지금 하는 일(reading, analyzing, writing 등). 화면이 이 값으로 문구를 골라요. */
    private String stage;
    /** running, done, failed */
    private String status;
    private LocalDateTime updatedAt;
}
