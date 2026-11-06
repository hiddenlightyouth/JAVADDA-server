package dev.hidly.javadda.common.response;

import lombok.Getter;

@Getter
public enum ErrorCode {
    INVALID_REQUEST("C001", "잘못된 요청입니다.", 400),
    INVALID_PARAMETER("C002", "유효하지 않은 파라미터입니다.", 400),
    RESUME_FILE_INVALID("C4001", "PDF 파일만 올릴 수 있습니다.", 400),
    RESUME_LINK_INVALID("C4002", "GitHub나 노션 링크만 올릴 수 있습니다.", 400),
    RESUME_SKILLS_EMPTY("C4003", "이력서에서 읽은 역량이 없습니다.", 400),
    PASSWORD_RESET_SOCIAL_ONLY("C4007", "GitHub로만 가입한 계정은 비밀번호를 초기화할 수 없습니다.", 400),
    PASSWORD_SAME("C4008", "새 비밀번호가 지금 비밀번호와 같습니다.", 400),
    PASSWORD_NOT_SET("C4009", "GitHub로만 가입한 계정은 비밀번호가 없습니다.", 400),
    SOCIAL_LOGIN_DISABLED("C4006", "지금은 이 방법으로 로그인할 수 없습니다.", 400),
    SOCIAL_EMAIL_MISSING("C4016", "GitHub 계정에 인증된 대표 이메일이 없습니다.", 400),
    AI_MODEL_INVALID("C4004", "지원하지 않는 AI 모델입니다.", 400),
    GITHUB_CONNECT_FAILED("C4005", "GitHub 계정을 연결하지 못했습니다.", 400),
    VERIFICATION_INVALID("C4011", "인증 정보가 유효하지 않습니다.", 401),
    PASSWORD_INVALID("C4012", "비밀번호가 일치하지 않습니다.", 401),
    TOKEN_INVALID("C4013", "유효하지 않은 토큰입니다.", 401),
    API_KEY_REQUIRED("C4014", "API 키가 필요합니다. X-API-Key 헤더에 키를 넣어 주세요.", 401),
    API_KEY_INVALID("C4015", "유효하지 않은 API 키입니다.", 401),
    SOCIAL_LOGIN_FAILED("C4018", "소셜 계정을 확인하지 못했습니다.", 401),
    ACCESS_DENIED("C403", "승인되지 않은 사용자입니다.", 403),
    API_KEY_NOT_APPROVED("C4031", "승인되지 않았거나 사용이 중지된 API 키입니다.", 403),
    API_KEY_EXPIRED("C4032", "사용 기간이 만료된 API 키입니다.", 403),
    API_SCOPE_DENIED("C4033", "이 API를 사용할 권한이 없습니다.", 403),
    ACCOUNT_SUSPENDED("C4034", "이용이 정지된 계정입니다.", 403),
    USER_DATA_NOT_FOUND("C4041", "사용자를 찾을 수 없습니다.", 404),
    POSTING_NOT_FOUND("C4042", "공고를 찾을 수 없습니다.", 404),
    RESUME_NOT_FOUND("C4043", "이력서를 찾을 수 없습니다.", 404),
    REPORT_NOT_FOUND("C4044", "리포트를 찾을 수 없습니다.", 404),
    QUESTION_NOT_FOUND("C4045", "면접 질문을 찾을 수 없습니다.", 404),
    SESSION_NOT_FOUND("C4046", "로그인한 기기를 찾을 수 없습니다.", 404),
    GITHUB_NOT_CONNECTED("C4047", "GitHub 계정이 연결되어 있지 않습니다.", 404),
    GITHUB_REPO_NOT_FOUND("C4048", "GitHub 레포를 찾을 수 없습니다.", 404),
    DATA_NOT_FOUND("C404", "정보를 불러올 수 없습니다.", 404),
    METHOD_NOT_ALLOWED("C405", "지원하지 않는 요청 방식입니다.", 405),
    EMAIL_DUPLICATION("C4091", "이미 존재하는 이메일입니다.", 409),
    REPORT_NOT_READY("C4092", "리포트를 아직 만들고 있습니다.", 409),
    CRAWL_RUNNING("C4093", "이미 공고와 블로그를 모으고 있습니다.", 409),
    API_KEY_LIMIT("C4094", "API 키는 다섯 개까지 요청할 수 있습니다.", 409),
    API_KEY_CLOSED("C4095", "해지한 키는 바꿀 수 없습니다.", 409),
    SOCIAL_EMAIL_REGISTERED("C4096", "이미 이메일로 가입한 계정입니다.", 409),
    SOCIAL_ALREADY_LINKED("C4097", "이미 다른 계정에 연결된 소셜 계정입니다.", 409),
    SOCIAL_UNLINK_LAST("C4098", "로그인할 방법이 하나는 남아 있어야 합니다.", 409),
    API_KEY_NOT_ISSUABLE("C4099", "승인된 키만 발급할 수 있습니다.", 409),
    API_RATE_LIMITED("C429", "한도에 도달했습니다. 잠시 뒤에 다시 시도해 주세요.", 429),
    FILE_TOO_LARGE("C413", "파일이 너무 큽니다. 10MB까지 올릴 수 있습니다.", 413),
    RESUME_PARSE_FAILED("C4221", "서류에서 글을 읽지 못했습니다.", 422),
    UNKNOWN_ERROR("C500", "오류가 발생하였습니다.", 500),
    AI_WRITE_FAILED("C5031", "AI가 글을 쓰지 못했습니다.", 503),
    EXTERNAL_FETCH_FAILED("C502", "외부 서비스에서 서류를 가져오지 못했습니다.", 502);

    private final String code;
    private final String message;
    private final int httpStatus;

    ErrorCode(String code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }
}