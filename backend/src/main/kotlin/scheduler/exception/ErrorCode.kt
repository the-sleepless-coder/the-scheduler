package scheduler.exception

import org.springframework.http.HttpStatus

enum class ErrorCode(
    val status: HttpStatus,
    val message: String,
) {
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 틀렸습니다."),
    LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "토큰이 유효하지 않습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Refresh Token이 유효하지 않거나 만료되었습니다."),
    INVALID_CURRENT_PASSWORD(HttpStatus.UNAUTHORIZED, "현재 비밀번호가 올바르지 않습니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "Bad Request"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 항목을 찾을 수 없습니다."),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),
    REFRESH_TOKEN_ISSUE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Refresh Token 발급에 실패했습니다."),
    AUTH_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "인증 저장소에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    GOOGLE_LOGIN_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "Google 로그인이 설정되지 않았습니다."),
    INVALID_GOOGLE_FLOW(HttpStatus.UNAUTHORIZED, "Google 인증 절차가 만료되었거나 유효하지 않습니다. 다시 시작해주세요."),
    GOOGLE_SIGNUP_REQUIRED(HttpStatus.CONFLICT, "Google 계정으로 가입 동의를 완료해주세요."),
    GOOGLE_LINK_REQUIRED(HttpStatus.CONFLICT, "기존 계정으로 로그인한 뒤 Google 계정을 연결해주세요."),
    SOCIAL_ACCOUNT_CONFLICT(HttpStatus.CONFLICT, "이미 연결되었거나 사용할 수 없는 소셜 계정입니다."),
}
