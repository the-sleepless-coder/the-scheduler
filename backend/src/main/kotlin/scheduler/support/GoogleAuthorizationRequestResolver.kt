package scheduler.support

import jakarta.servlet.http.HttpServletRequest
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest
import scheduler.exception.ApiException

class GoogleAuthorizationRequestResolver(
    registrations: ClientRegistrationRepository,
    private val session: GoogleOAuthSession,
) : OAuth2AuthorizationRequestResolver {
    private val delegate = DefaultOAuth2AuthorizationRequestResolver(registrations, "/oauth2/authorization")

    override fun resolve(request: HttpServletRequest): OAuth2AuthorizationRequest? =
        prepare(request, delegate.resolve(request))

    override fun resolve(request: HttpServletRequest, clientRegistrationId: String): OAuth2AuthorizationRequest? =
        prepare(request, delegate.resolve(request, clientRegistrationId))

    private fun prepare(request: HttpServletRequest, authorization: OAuth2AuthorizationRequest?): OAuth2AuthorizationRequest? {
        if (authorization == null) return null
        try {
            session.begin(request, authorization.state ?: throw scheduler.exception.InvalidGoogleFlow(), request.getParameter("intent") == "link")
        } catch (error: ApiException) {
            throw OAuth2AuthenticationException(OAuth2Error("invalid_google_flow"), error)
        }
        return OAuth2AuthorizationRequest.from(authorization)
            .additionalParameters { it["prompt"] = "select_account" }
            .build()
    }
}
