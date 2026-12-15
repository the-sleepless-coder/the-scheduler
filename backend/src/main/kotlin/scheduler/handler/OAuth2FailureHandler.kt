package scheduler.handler

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.AuthenticationException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.AuthenticationFailureHandler
import scheduler.config.GoogleOAuthProperties
import scheduler.support.GoogleOAuthSession

class OAuth2FailureHandler(
    private val session: GoogleOAuthSession,
    private val properties: GoogleOAuthProperties,
) : AuthenticationFailureHandler {
    override fun onAuthenticationFailure(request: HttpServletRequest, response: HttpServletResponse, exception: AuthenticationException) {
        session.clear(request, response)
        SecurityContextHolder.clearContext()
        response.sendRedirect(properties.failureUrl)
    }
}
