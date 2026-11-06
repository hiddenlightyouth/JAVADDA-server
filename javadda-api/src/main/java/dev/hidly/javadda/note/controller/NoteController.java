package dev.hidly.javadda.note.controller;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.security.SecurityUtil;
import dev.hidly.javadda.note.data.dto.NoteRequestDto;
import dev.hidly.javadda.note.data.dto.NoteResponseDto;
import dev.hidly.javadda.note.service.NoteService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/notes")
@RequiredArgsConstructor
public class NoteController {
    private final NoteService noteService;

    @GetMapping
    @Operation(summary = "면접 노트 목록 조회")
    public GlobalResponse<List<NoteResponseDto>> getNotes() {
        return noteService.getNotes(SecurityUtil.getUsername());
    }

    @PutMapping("/{skill}")
    @Operation(summary = "스킬의 면접 노트 저장")
    public GlobalResponse<NoteResponseDto> saveNote(@PathVariable String skill, @Valid @RequestBody NoteRequestDto noteRequestDto) {
        return noteService.saveNote(SecurityUtil.getUsername(), skill, noteRequestDto);
    }
}
