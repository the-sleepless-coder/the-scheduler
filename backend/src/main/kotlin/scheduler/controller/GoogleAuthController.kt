package scheduler.controller

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import scheduler.config.GoogleOAuthProperties
import scheduler.model.ApiResponse
import scheduler.model.dto.*
import scheduler.service.GoogleAuthService
import scheduler.support.GoogleFlowPurpose
import scheduler.support.GoogleOAuthSession
import scheduler.support.RefreshTokenCookie

@RestController
@RequestMapping("/api/auth/google")
class GoogleAuthController(
    private val properties: GoogleOAuthProperties,
    private val session: GoogleOAuthSession,
    private val googleAuth: GoogleAuthService,
    private val refreshCookie: RefreshTokenCookie,
) {
    @GetMapping("/options")
    fun options(): ApiResponse<GoogleLoginOptionsDto> = ApiResponse(data = GoogleLoginOptionsDto(properties.enabled))

    @GetMapping("/connection")
    fun connection(@AuthenticationPrincipal user: CustomUserDetails, response: HttpServletResponse): ApiResponse<GoogleConnectionDto> {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store")
        return ApiResponse(data = googleAuth.connection(user.id, properties.enabled))
    }

    @PostMapping("/result")
    fun result(request: HttpServletRequest, response: HttpServletResponse): ApiResponse<GoogleAuthResultDto> {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store")
        return ApiResponse(data = googleAuth.result(session.pending(request)))
    }

    @PostMapping("/login")
    fun login(
        request: HttpServletRequest, response: HttpServletResponse,
        @CookieValue(name = RefreshTokenCookie.NAME, required = false) currentRefreshToken: String?,
    ): ApiResponse<LoginResponseDto> {
        val auth = session.complete(request, response, GoogleFlowPurpose.LOGIN) {
            googleAuth.login(it.identity, currentRefreshToken)
        }
        refreshCookie.write(response, auth.refreshToken)
        return ApiResponse(data = LoginResponseDto(auth.accessToken, auth.user))
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    fun signup(
        @Valid @RequestBody body: GoogleSignupRequest,
        request: HttpServletRequest, response: HttpServletResponse,
        @CookieValue(name = RefreshTokenCookie.NAME, required = false) currentRefreshToken: String?,
    ): ApiResponse<RegisterResponseDto> {
        val auth = session.complete(request, response, GoogleFlowPurpose.LOGIN) {
            googleAuth.signup(it.identity, body, currentRefreshToken)
        }
        refreshCookie.write(response, auth.refreshToken)
        return ApiResponse(code = 201, data = RegisterResponseDto(auth.accessToken, auth.user))
    }

    @PostMapping("/link/start")
    fun startLink(
        @AuthenticationPrincipal user: CustomUserDetails,
        @Valid @RequestBody body: GoogleLinkStartRequest,
        request: HttpServletRequest,
    ): ApiResponse<GoogleLinkStartResponseDto> {
        session.requireEnabled()
        googleAuth.verifyLinkStart(user.id, body)
        session.prepareLink(request, user.id)
        return ApiResponse(data = GoogleLinkStartResponseDto("/oauth2/authorization/google?intent=link"))
    }

    @PostMapping("/link")
    fun link(
        @AuthenticationPrincipal user: CustomUserDetails,
        @Valid @RequestBody body: GoogleLinkRequest,
        request: HttpServletRequest, response: HttpServletResponse,
    ): ApiResponse<GoogleLinkResponseDto> {
        session.complete(request, response, GoogleFlowPurpose.LINK, user.id) {
            googleAuth.link(user.id, it.identity, body)
        }
        return ApiResponse(data = GoogleLinkResponseDto())
    }

    @PostMapping("/cancel")
    fun cancel(request: HttpServletRequest, response: HttpServletResponse): ApiResponse<GoogleCancelResponseDto> {
        session.clear(request, response)
        return ApiResponse(data = GoogleCancelResponseDto())
    }
}
