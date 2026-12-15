package scheduler.config

import java.net.URI
import java.time.Duration
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("scheduler.google")
class GoogleOAuthProperties(
    val flowTtl: Duration,
    val enabled: Boolean = false,
    val clientId: String = "",
    val clientSecret: String = "",
    val redirectUri: String = "http://localhost:5004/login/oauth2/code/google",
    val frontendUrl: String = "http://localhost:5003",
) {
    init {
        require(!flowTtl.isNegative && !flowTtl.isZero && flowTtl <= Duration.ofMinutes(15))
        if (enabled) {
            require(clientId.isNotBlank() && clientSecret.isNotBlank()) { "Google OAuth credentials are required" }
            for (value in listOf(redirectUri, frontendUrl)) {
                val uri = URI(value)
                require(uri.host != null && uri.userInfo == null && uri.rawQuery == null && uri.fragment == null)
                require(uri.scheme == "https" || (uri.scheme == "http" && uri.host in listOf("localhost", "127.0.0.1"))) {
                    "Google OAuth URLs require HTTPS except on localhost"
                }
            }
            require(URI(frontendUrl).path in listOf("", "/")) { "frontend-url must be an origin" }
        }
    }

    val completionUrl: String get() = frontendUrl.trimEnd('/') + "/oauth2/complete"
    val failureUrl: String get() = frontendUrl.trimEnd('/') + "/oauth2/failure"
}
