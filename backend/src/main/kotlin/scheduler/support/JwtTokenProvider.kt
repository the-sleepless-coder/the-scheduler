package scheduler.support

import com.nimbusds.jose.JOSEException
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jose.crypto.MACVerifier
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import java.text.ParseException
import java.time.Instant
import java.util.Date
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import scheduler.config.AuthProperties

@Component
class JwtTokenProvider(
    @Value("\${scheduler.jwt-secret}") secret: String,
    private val properties: AuthProperties,
) {
    private val key = secret.toByteArray().let { it.copyOf(maxOf(32, it.size)) }

    fun issueAccessToken(id: Int, email: String): String {
        val now = Instant.now()
        val header = JWSHeader.Builder(JWSAlgorithm.HS256)
            .type(JOSEObjectType.JWT)
            .build()
        val claims = JWTClaimsSet.Builder()
            .claim("sub", id)
            .claim("email", email)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(properties.accessTokenTtl)))
            .build()
        val jwt = SignedJWT(header, claims)
        jwt.sign(MACSigner(key))
        return jwt.serialize()
    }

    fun readAccessToken(token: String): Int? = try {
        val jwt = SignedJWT.parse(token)
        if (jwt.header.algorithm != JWSAlgorithm.HS256 || !jwt.verify(MACVerifier(key))) null
        else {
            val claims = jwt.payload.toJSONObject()
            val id = (claims?.get("sub") as? Number)?.toString()?.toIntOrNull()
            val email = claims?.get("email") as? String
            val now = Instant.now().epochSecond
            val exp = (claims?.get("exp") as? Number)?.toLong()
            val nbf = (claims?.get("nbf") as? Number)?.toLong()
            if (id == null || email == null || exp == null || exp <= now || (nbf != null && nbf > now))
                null else id
        }
    } catch (_: ParseException) {
        null
    } catch (_: JOSEException) {
        null
    }
}
