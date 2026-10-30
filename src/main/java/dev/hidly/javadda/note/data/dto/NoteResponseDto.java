package dev.hidly.javadda.note.data.dto;

import dev.hidly.javadda.note.data.entity.InterviewNote;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 프론트엔드의 InterviewNote와 같은 모양이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoteResponseDto {
    private String skill;
    private String text;
    private LocalDateTime savedAt;

    public static NoteResponseDto from(InterviewNote note) {
        return NoteResponseDto.builder()
                .skill(note.getSkill())
                .text(note.getContent())
                .savedAt(note.getSavedAt())
                .build();
    }
}
