package scheduler.controller

import jakarta.validation.Valid
import jakarta.servlet.http.HttpServletResponse
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.HttpHeaders
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import scheduler.model.ApiResponse
import scheduler.model.dto.CustomUserDetails
import scheduler.model.dto.ChangePasswordResponseDto
import scheduler.model.dto.LoginResponseDto
import scheduler.model.dto.RegisterResponseDto
import scheduler.model.dto.ChangePasswordRequest
import scheduler.model.dto.LoginRequest
import scheduler.model.dto.RegisterRequest
import scheduler.model.dto.RefreshResponseDto
import scheduler.model.dto.LogoutResponseDto
import scheduler.exception.InvalidRefreshToken
import scheduler.service.AuthService
import scheduler.service.RefreshTokenService
import scheduler.support.RefreshTokenCookie
import scheduler.support.GoogleOAuthSession

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
    private val refreshTokenService: RefreshTokenService,
    private val refreshTokenCookie: RefreshTokenCookie,
    private val googleSession: GoogleOAuthSession,
) {
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(
        @Valid @RequestBody request: RegisterRequest,
        @CookieValue(name = RefreshTokenCookie.NAME, required = false) currentRefreshToken: String?,
        response: HttpServletResponse,
        httpRequest: HttpServletRequest,
    ): ApiResponse<RegisterResponseDto> {
        val session = authService.register(request, currentRefreshToken)
        googleSession.clear(httpRequest, response)
        refreshTokenCookie.write(response, session.refreshToken)
        return ApiResponse(code = 201, data = RegisterResponseDto(session.accessToken, session.user))
    }

    @PostMapping("/login")
    fun login(
        @Valid @RequestBody request: LoginRequest,
        @CookieValue(name = RefreshTokenCookie.NAME, required = false) currentRefreshToken: String?,
        response: HttpServletResponse,
        httpRequest: HttpServletRequest,
    ): ApiResponse<LoginResponseDto> {
        val session = authService.login(request, currentRefreshToken)
        googleSession.clear(httpRequest, response)
        refreshTokenCookie.write(response, session.refreshToken)
        return ApiResponse(data = LoginResponseDto(session.accessToken, session.user))
    }

    @PostMapping("/refresh")
    fun refresh(
        @CookieValue(name = RefreshTokenCookie.NAME, required = false) token: String?,
        response: HttpServletResponse,
    ): ApiResponse<RefreshResponseDto> {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store")
        return try {
            refreshTokenService.refresh(token)
        } catch (error: InvalidRefreshToken) {
            refreshTokenCookie.clear(response)
            throw error
        }
    }

    @PostMapping("/logout")
    fun logout(
        @CookieValue(name = RefreshTokenCookie.NAME, required = false) token: String?,
        response: HttpServletResponse,
        request: HttpServletRequest,
    ): ApiResponse<LogoutResponseDto> {
        refreshTokenService.revoke(token)
        googleSession.clear(request, response)
        refreshTokenCookie.clear(response)
        return ApiResponse(data = LogoutResponseDto())
    }

    @PostMapping("/change-password")
    fun changePassword(
        @AuthenticationPrincipal user: CustomUserDetails,
        @Valid @RequestBody request: ChangePasswordRequest,
    ): ApiResponse<ChangePasswordResponseDto> = authService.changePassword(user.id, request)
}
