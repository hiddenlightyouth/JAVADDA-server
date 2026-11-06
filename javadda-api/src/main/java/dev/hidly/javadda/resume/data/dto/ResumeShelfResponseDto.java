package dev.hidly.javadda.resume.data.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 올려 둔 서류 전부(최근 것부터)와 대표 서류의 아이디예요. 프론트엔드의 ResumeShelf와 같은 모양이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeShelfResponseDto {
    private Long primaryId;
    private List<ResumeResponseDto> list;
}
