package scheduler.exception

open class ApiException(
    val code: ErrorCode,
    override var message: String? = code.message,
) : RuntimeException(
    message ?: code.message
)

class Unauthorized : ApiException(ErrorCode.UNAUTHORIZED)

class LoginRequired : ApiException(ErrorCode.LOGIN_REQUIRED)

class InvalidRefreshToken : ApiException(ErrorCode.INVALID_REFRESH_TOKEN)

class RefreshTokenIssueFailed : ApiException(ErrorCode.REFRESH_TOKEN_ISSUE_FAILED)

class RefreshTokenStorageUnavailable(cause: Throwable) : ApiException(ErrorCode.AUTH_SERVICE_UNAVAILABLE) {
    init { initCause(cause) }
}

class InvalidCurrentPassword : ApiException(ErrorCode.INVALID_CURRENT_PASSWORD)

class EmailAlreadyExists : ApiException(ErrorCode.EMAIL_ALREADY_EXISTS)

class GoogleLoginDisabled : ApiException(ErrorCode.GOOGLE_LOGIN_DISABLED)
class InvalidGoogleFlow : ApiException(ErrorCode.INVALID_GOOGLE_FLOW)
class GoogleSignupRequired : ApiException(ErrorCode.GOOGLE_SIGNUP_REQUIRED)
class GoogleLinkRequired : ApiException(ErrorCode.GOOGLE_LINK_REQUIRED)
class SocialAccountConflict : ApiException(ErrorCode.SOCIAL_ACCOUNT_CONFLICT)

class BadRequest(message: String = ErrorCode.BAD_REQUEST.message) : ApiException(ErrorCode.BAD_REQUEST, message)

class NotFound(message: String = ErrorCode.NOT_FOUND.message) : ApiException(ErrorCode.NOT_FOUND, message)
