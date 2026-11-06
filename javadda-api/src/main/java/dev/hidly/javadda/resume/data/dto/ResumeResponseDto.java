package dev.hidly.javadda.resume.data.dto;

import dev.hidly.javadda.resume.data.model.ResumeProjectDto;
import dev.hidly.javadda.resume.data.model.ResumeSkillDto;

import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.resume.data.enums.ResumeSource;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeResponseDto {
    private Long id;
    private String name;
    private ResumeSource source;
    private String link;
    private LocalDateTime uploadedAt;
    private List<ResumeSkillDto> skills;
    private List<String> paragraphs;
    /** GitHub 레포로 만든 서류의 프로젝트 경험. 올린 서류는 빈 목록이에요. */
    private List<ResumeProjectDto> projects;
    private boolean primary;
    /** 서류를 읽은 AI 모델의 아이디. 스킬 사전으로 읽었으면 rules예요. */
    private String analyzedBy;

    public static ResumeResponseDto from(Resume resume) {
        return ResumeResponseDto.builder()
                .id(resume.getId())
                .name(resume.getName())
                .source(resume.getSource())
                .link(resume.getLink())
                .uploadedAt(resume.getUploadedAt())
                .skills(resume.getSkills())
                .paragraphs(resume.getParagraphs())
                .projects(resume.getProjects() == null ? List.of() : resume.getProjects())
                .primary(resume.isPrimary())
                .analyzedBy(resume.getAnalyzedBy())
                .build();
    }
}
