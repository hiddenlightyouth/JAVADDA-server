package dev.hidly.javadda.ai.data.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** /config의 ai 값이에요. 키가 있는 공급자의 모델만 담아요. 비어 있으면 AI 없이 규칙으로 계산해요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiConfigResponseDto {
    private String defaultModel;
    private List<AiModelResponseDto> models;
}
