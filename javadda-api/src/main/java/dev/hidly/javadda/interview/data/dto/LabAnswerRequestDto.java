package dev.hidly.javadda.interview.data.dto;

import dev.hidly.javadda.interview.data.enums.InterviewerPersona;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 잡아따 Labs의 기술 면접에서 리포트 없이 질문 하나의 답을 채점할 때 보내요. 질문 글은 화면이 모아 둔 기술 면접 질문이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabAnswerRequestDto {
    /** 화면 목록의 질문 아이디(be-1, fe-1)예요. 지난 기록을 질문마다 묶을 때 써요. */
    @NotBlank
    @Size(max = 50)
    private String questionId;

    @NotBlank
    @Size(max = 300)
    private String question;

    /** 질문의 분야 이름(Spring과 애플리케이션 계층 등)이에요. 채점할 때 맥락으로만 써요. */
    @Size(max = 100)
    private String topic;

    @NotBlank
    @Size(max = 5000)
    private String answer;

    /** 고른 가상 면접관(balanced, friendly, strict)이에요. 없으면 balanced예요. */
    private InterviewerPersona interviewer;
}
