package scheduler.support

import jakarta.servlet.http.HttpServletResponse
import java.time.Duration
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Component
import scheduler.config.AuthProperties

@Component
class RefreshTokenCookie(private val properties: AuthProperties) {
    fun write(response: HttpServletResponse, token: String) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store")
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(token, properties.refreshTokenTtl).toString())
    }

    fun clear(response: HttpServletResponse) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store")
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
    }

    private fun cookie(value: String, maxAge: Duration): ResponseCookie = ResponseCookie.from(NAME, value)
        .httpOnly(true)
        .secure(properties.cookieSecure)
        .sameSite("Lax")
        .path("/api/auth")
        .maxAge(maxAge)
        .build()

    companion object {
        const val NAME = "refreshToken"
    }
}
