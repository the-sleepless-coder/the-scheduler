package scheduler.repository

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Duration
import java.util.HexFormat
import org.springframework.dao.DataAccessException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Repository
import scheduler.exception.RefreshTokenStorageUnavailable

@Repository
class RefreshTokenRepository(private val redis: StringRedisTemplate) {
    fun saveIfAbsent(token: String, userId: Int, ttl: Duration): Boolean = withRedis {
        checkNotNull(redis.opsForValue().setIfAbsent(key(token), userId.toString(), ttl))
    }

    fun findUserId(token: String): Int? = withRedis {
        redis.opsForValue().get(key(token))?.toIntOrNull()
    }

    fun delete(token: String) {
        withRedis { redis.delete(key(token)) }
    }

    private fun key(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(token.toByteArray(StandardCharsets.UTF_8))
        return "refreshToken:${HexFormat.of().formatHex(digest)}"
    }

    private fun <T> withRedis(operation: () -> T): T = try {
        operation()
    } catch (error: DataAccessException) {
        throw RefreshTokenStorageUnavailable(error)
    }
}
