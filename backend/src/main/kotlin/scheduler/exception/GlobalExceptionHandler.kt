package scheduler.exception

import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.AuthenticationServiceException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.core.AuthenticationException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import scheduler.model.ApiResponse

@RestControllerAdvice
class GlobalExceptionHandler {
    private val logger = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(AuthenticationException::class)
    fun handleAuthenticationException(
        error: AuthenticationException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiResponse<Any>> {
        val code = when {
            error is AuthenticationServiceException -> ErrorCode.INTERNAL_SERVER_ERROR
            request.getAttribute("invalidToken") == true -> ErrorCode.INVALID_TOKEN
            error is BadCredentialsException -> ErrorCode.UNAUTHORIZED
            else -> ErrorCode.LOGIN_REQUIRED
        }
        if (error is AuthenticationServiceException) logger.error("사용자 인증 처리 중 서버 오류가 발생했습니다.", error)
        val response = ApiResponse<Any>(code = code.status.value(), message = code.message)
        val headers = HttpHeaders()
        if (code == ErrorCode.INVALID_TOKEN || code == ErrorCode.LOGIN_REQUIRED) {
            headers.set(HttpHeaders.WWW_AUTHENTICATE,
                if (code == ErrorCode.INVALID_TOKEN) "Bearer error=\"invalid_token\"" else "Bearer")
        }
        return ResponseEntity(response, headers, code.status)
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDeniedException(): ResponseEntity<ApiResponse<Any>> {
        val code = ErrorCode.ACCESS_DENIED
        val response = ApiResponse<Any>(code = code.status.value(), message = code.message)
        return ResponseEntity(response, code.status)
    }

    @ExceptionHandler(ApiException::class)
    fun handleApiException(error: ApiException): ResponseEntity<ApiResponse<Any>> {
        if (error is RefreshTokenStorageUnavailable) logger.error("Refresh Token 저장소에 연결할 수 없습니다.", error)
        if (error is RefreshTokenIssueFailed) logger.error("Refresh Token 발급 중 키 충돌이 발생했습니다.")
        val response = ApiResponse<Any>(code = error.code.status.value(), message = error.message ?: error.code.message)
        return ResponseEntity(response, error.code.status)
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun invalidNumber(): ResponseEntity<ApiResponse<Any>> {
        val code = ErrorCode.BAD_REQUEST
        val response = ApiResponse<Any>(code = code.status.value(), message = "Validation failed (numeric string is expected)")
        return ResponseEntity(response, code.status)
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun invalidFields(error: MethodArgumentNotValidException): ResponseEntity<ApiResponse<Any>> {
        val code = ErrorCode.BAD_REQUEST
        val message = error.bindingResult.fieldErrors
            .sortedWith(compareBy({ it.field }, { it.code }))
            .mapNotNull { it.defaultMessage }
            .distinct()
            .joinToString(", ")
            .ifBlank { code.message }
        val response = ApiResponse<Any>(code = code.status.value(), message = message)
        return ResponseEntity(response, code.status)
    }

    @ExceptionHandler(HttpMessageNotReadableException::class, MissingServletRequestParameterException::class)
    fun invalidRequest(error: Exception): ResponseEntity<ApiResponse<Any>> {
        val code = ErrorCode.BAD_REQUEST
        val message = if (error is MissingServletRequestParameterException && error.parameterName == "memoItemId")
            "Validation failed (numeric string is expected)" else code.message
        val response = ApiResponse<Any>(code = code.status.value(), message = message)
        return ResponseEntity(response, code.status)
    }
}
