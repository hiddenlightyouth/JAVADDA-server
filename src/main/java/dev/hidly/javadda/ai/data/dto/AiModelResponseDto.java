package dev.hidly.javadda.ai.data.dto;

import dev.hidly.javadda.ai.data.enums.AiProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 설정 창에서 고를 수 있는 AI 모델 하나예요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiModelResponseDto {
    private String id;
    private AiProvider provider;
    private String label;
}
