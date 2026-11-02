package dev.hidly.javadda.config.data.dto;

import dev.hidly.javadda.ai.data.dto.AiConfigResponseDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 서버가 지원하는 기능이에요. 프론트엔드 `api.ts`의 ServerConfig와 같은 모양이고, 꺼진 기능은 화면이 버튼을 숨겨요.
 * 진단 기능은 늘 켜져 있어서 따로 적지 않아요.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServerConfigResponseDto {
    private boolean admin;
    private boolean feedback;
    private String githubClientId;
    private String kakaoClientId;
    private boolean socialAppLink;
    private boolean socialUnlink;
    private boolean withdraw;
    private boolean usage;
    /** GitHub 계정 연결(이력서 만들기)에 쓰는 OAuth App의 Client ID. 연결을 켜 두지 않았으면 null이에요. 로그인용 githubClientId와 따로예요. */
    private String githubConnectClientId;
    /** 고를 수 있는 AI 모델과 기본 모델 */
    private AiConfigResponseDto ai;
}
