package scheduler.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("scheduler.auth")
data class AuthProperties(
    val accessTokenTtl: Duration,
    val refreshTokenTtl: Duration,
    val cookieSecure: Boolean = false,
    val allowedOrigins: List<String> = listOf("http://localhost:5003", "http://127.0.0.1:5003"),
) {
    init {
        require(accessTokenTtl.seconds > 0) { "Access Token TTL must be at least one second" }
        require(refreshTokenTtl.seconds > 0) { "Refresh Token TTL must be at least one second" }
        require(allowedOrigins.isNotEmpty() && allowedOrigins.none { it == "null" || '*' in it }) {
            "Cookie authentication requires explicit allowed origins"
        }
    }
}
