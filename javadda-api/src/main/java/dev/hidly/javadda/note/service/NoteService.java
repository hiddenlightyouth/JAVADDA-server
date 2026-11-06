package dev.hidly.javadda.note.service;

import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.note.data.dto.NoteRequestDto;
import dev.hidly.javadda.note.data.dto.NoteResponseDto;
import dev.hidly.javadda.note.data.entity.InterviewNote;
import dev.hidly.javadda.note.data.repository.InterviewNoteRepository;
import dev.hidly.javadda.skill.service.SkillService;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NoteService {
    private final InterviewNoteRepository interviewNoteRepository;
    private final AuthService authService;
    private final SkillService skillService;

    @Transactional(readOnly = true)
    public GlobalResponse<List<NoteResponseDto>> getNotes(String email) {
        User user = authService.getUserEntity(email);
        return GlobalResponse.ok(
                interviewNoteRepository.findAllByUserOrderBySavedAtDesc(user).stream()
                        .map(NoteResponseDto::from)
                        .toList()
        );
    }

    /** 스킬의 면접 노트를 저장해요. 이미 있으면 새 글로 바꿔요. */
    @Transactional
    public GlobalResponse<NoteResponseDto> saveNote(String email, String skill, NoteRequestDto noteRequestDto) {
        User user = authService.getUserEntity(email);
        String name = skillService.getDictionary().canonical(skill);
        InterviewNote note = interviewNoteRepository.findByUserAndSkill(user, name)
                .orElseGet(() -> InterviewNote.builder().user(user).skill(name).build());
        note.setContent(noteRequestDto.getText());
        note.setSavedAt(LocalDateTime.now());

        return GlobalResponse.ok(NoteResponseDto.from(interviewNoteRepository.save(note)));
    }
}
