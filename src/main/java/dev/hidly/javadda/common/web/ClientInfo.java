package dev.hidly.javadda.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

/**
 * 요청을 보낸 기기의 정보예요. 로그인한 기기와 로그인 기록에 보여주려고만 써요(권한 판단에는 쓰지 않아요).
 * 서버 앞에 프록시(Cloudflare 등)가 있으면 실제 주소가 헤더에 오니, CF-Connecting-IP, X-Forwarded-For의 첫 값, X-Real-IP, 연결 주소 순서로 봐요.
 * 이 헤더는 보내는 쪽이 바꿀 수 있어서, 보여주는 값일 뿐 믿을 수 있는 값은 아니에요.
 */
public record ClientInfo(String userAgent, String ipAddress) {
    private static final int MAX_USER_AGENT = 500;
    private static final int MAX_IP = 64;

    public static ClientInfo from(HttpServletRequest request) {
        return new ClientInfo(cut(request.getHeader(HttpHeaders.USER_AGENT), MAX_USER_AGENT), cut(ipOf(request), MAX_IP));
    }

    private static String ipOf(HttpServletRequest request) {
        String cloudflare = request.getHeader("CF-Connecting-IP");
        if (cloudflare != null && !cloudflare.isBlank()) {
            return cloudflare.strip();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].strip();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) {
            return real.strip();
        }
        return request.getRemoteAddr();
    }

    private static String cut(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.strip();
        return text.length() > max ? text.substring(0, max) : text;
    }
}
