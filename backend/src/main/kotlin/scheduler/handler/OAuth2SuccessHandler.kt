package scheduler.handler

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository
import org.springframework.security.oauth2.core.oidc.user.OidcUser
import org.springframework.security.web.authentication.AuthenticationSuccessHandler
import org.springframework.web.servlet.HandlerExceptionResolver
import scheduler.config.GoogleOAuthProperties
import scheduler.exception.InvalidGoogleFlow
import scheduler.model.dto.GoogleIdentityDto
import scheduler.support.GoogleOAuthSession

class OAuth2SuccessHandler(
    private val session: GoogleOAuthSession,
    private val properties: GoogleOAuthProperties,
    private val authorizedClients: OAuth2AuthorizedClientRepository,
    private val exceptionResolver: HandlerExceptionResolver,
) : AuthenticationSuccessHandler {
    override fun onAuthenticationSuccess(request: HttpServletRequest, response: HttpServletResponse, authentication: Authentication) {
        try {
            val oauth = authentication as? OAuth2AuthenticationToken ?: throw InvalidGoogleFlow()
            val user = oauth.principal as? OidcUser ?: throw InvalidGoogleFlow()
            if (oauth.authorizedClientRegistrationId != "google") throw InvalidGoogleFlow()
            val token = user.idToken
            val email = token.email ?: throw InvalidGoogleFlow()
            val subject = token.subject ?: throw InvalidGoogleFlow()
            if (token.emailVerified != true || email.length > 255 || subject.isBlank() || subject.length > 255) {
                throw InvalidGoogleFlow()
            }
            // Spring has already verified the ID token. Retain only the identity, not Google's tokens.
            authorizedClients.removeAuthorizedClient("google", authentication, request, response)
            session.authenticated(request, GoogleIdentityDto(subject, email, user.fullName))
            response.setHeader("Cache-Control", "no-store")
            response.sendRedirect(properties.completionUrl)
        } catch (error: Exception) {
            session.clear(request, response)
            if (exceptionResolver.resolveException(request, response, null, error) == null) throw error
        } finally {
            SecurityContextHolder.clearContext()
        }
    }
}
