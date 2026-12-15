package scheduler.support

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.io.Serializable
import java.time.Clock
import java.time.Duration
import java.time.Instant
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Component
import scheduler.config.AuthProperties
import scheduler.config.GoogleOAuthProperties
import scheduler.exception.GoogleLoginDisabled
import scheduler.exception.InvalidGoogleFlow
import scheduler.model.dto.GoogleIdentityDto

enum class GoogleFlowPurpose { LOGIN, LINK }

class PendingGoogleAuthentication(
    val identity: GoogleIdentityDto,
    val purpose: GoogleFlowPurpose,
    val userId: Int?,
    val expiresAt: Instant,
) : Serializable

private class GoogleAuthorizationFlow(
    val state: String,
    val purpose: GoogleFlowPurpose,
    val userId: Int?,
    val expiresAt: Instant,
) : Serializable

private class GoogleLinkIntent(val userId: Int, val expiresAt: Instant) : Serializable

// Only the servlet container's local HTTP session is used. No Redis or Spring Session storage.
@Component
class GoogleOAuthSession(
    private val properties: GoogleOAuthProperties,
    private val authProperties: AuthProperties,
    private val clock: Clock,
) {
    fun requireEnabled() {
        if (!properties.enabled) throw GoogleLoginDisabled()
    }

    fun prepareLink(request: HttpServletRequest, userId: Int) {
        requireEnabled()
        request.getSession(false)?.invalidate()
        request.getSession(true).setAttribute(INTENT, GoogleLinkIntent(userId, deadline()))
    }

    fun begin(request: HttpServletRequest, state: String, linking: Boolean) {
        requireEnabled()
        if (!linking) {
            request.getSession(false)?.invalidate()
            request.getSession(true).setAttribute(FLOW,
                GoogleAuthorizationFlow(state, GoogleFlowPurpose.LOGIN, null, deadline()))
            return
        }
        val session = request.getSession(false) ?: throw InvalidGoogleFlow()
        synchronized(session) {
            val intent = session.getAttribute(INTENT) as? GoogleLinkIntent ?: throw InvalidGoogleFlow()
            if (!clock.instant().isBefore(intent.expiresAt)) throw InvalidGoogleFlow()
            session.removeAttribute(INTENT)
            session.removeAttribute(PENDING)
            session.setAttribute(FLOW, GoogleAuthorizationFlow(state, GoogleFlowPurpose.LINK, intent.userId, intent.expiresAt))
        }
    }

    fun authenticated(request: HttpServletRequest, identity: GoogleIdentityDto) {
        val session = request.getSession(false) ?: throw InvalidGoogleFlow()
        synchronized(session) {
            val flow = session.getAttribute(FLOW) as? GoogleAuthorizationFlow ?: throw InvalidGoogleFlow()
            if (request.getParameter("state") != flow.state || !clock.instant().isBefore(flow.expiresAt)) throw InvalidGoogleFlow()
            session.removeAttribute(FLOW)
            session.setAttribute(PENDING, PendingGoogleAuthentication(identity, flow.purpose, flow.userId, flow.expiresAt))
        }
    }

    fun pending(request: HttpServletRequest): PendingGoogleAuthentication {
        requireEnabled()
        val session = request.getSession(false) ?: throw InvalidGoogleFlow()
        synchronized(session) {
            val pending = session.getAttribute(PENDING) as? PendingGoogleAuthentication ?: throw InvalidGoogleFlow()
            if (!clock.instant().isBefore(pending.expiresAt)) {
                session.invalidate()
                throw InvalidGoogleFlow()
            }
            return pending
        }
    }

    fun <T> complete(
        request: HttpServletRequest,
        response: HttpServletResponse,
        purpose: GoogleFlowPurpose,
        userId: Int? = null,
        action: (PendingGoogleAuthentication) -> T,
    ): T {
        val session = request.getSession(false) ?: throw InvalidGoogleFlow()
        synchronized(session) {
            val pending = pending(request)
            if (pending.purpose != purpose || pending.userId != userId) throw InvalidGoogleFlow()
            // Hold the per-session lock through commit/token issuance so concurrent requests cannot reuse a flow.
            val result = action(pending)
            clear(request, response)
            return result
        }
    }

    fun clear(request: HttpServletRequest, response: HttpServletResponse) {
        request.getSession(false)?.invalidate()
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store")
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE_NAME, "")
            .path("/").httpOnly(true).secure(authProperties.cookieSecure).sameSite("Lax")
            .maxAge(Duration.ZERO).build().toString())
    }

    private fun deadline(): Instant = clock.instant().plus(properties.flowTtl)

    companion object {
        const val COOKIE_NAME = "SCH_OAUTH"
        private const val FLOW = "scheduler.google.authorization"
        private const val INTENT = "scheduler.google.link-intent"
        private const val PENDING = "scheduler.google.pending"
    }
}
