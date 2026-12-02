package scheduler.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import scheduler.config.AuthProperties
import scheduler.exception.InvalidRefreshToken
import scheduler.exception.RefreshTokenIssueFailed
import scheduler.model.ApiResponse
import scheduler.model.dto.RefreshResponseDto
import scheduler.repository.RefreshTokenRepository
import scheduler.repository.UserRepository
import scheduler.support.JwtTokenProvider
import java.security.SecureRandom
import java.util.*

@Service
class RefreshTokenService(
    private val refreshTokenRepository: RefreshTokenRepository,
    private val userRepository: UserRepository,
    private val jwtTokenProvider: JwtTokenProvider,
    private val properties: AuthProperties,
) {
    private val secureRandom = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val tokenPattern = Regex("[A-Za-z0-9_-]{43}")

    // 사용자 정보를 확인 후, 새로운 리프레쉬 토큰 발급 | 기존 리프레쉬 토큰 삭제
    fun issue(userId: Int, currentRefreshToken: String?): String {
        val bytes = ByteArray(32).also(secureRandom::nextBytes)
        val newRefreshToken = encoder.encodeToString(bytes)
        if (!refreshTokenRepository.saveIfAbsent(newRefreshToken, userId, properties.refreshTokenTtl)) {
            throw RefreshTokenIssueFailed()
        }
        revoke(currentRefreshToken)
        return newRefreshToken
    }

    @Transactional(readOnly = true)
    fun refresh(token: String?): ApiResponse<RefreshResponseDto> {
        if (token == null || !tokenPattern.matches(token)) throw InvalidRefreshToken()
        val userId = refreshTokenRepository.findUserId(token) ?: throw InvalidRefreshToken()
        val user = userRepository.findByIdAndDeletedAtIsNull(userId)
        if (user == null) {
            refreshTokenRepository.delete(token)
            throw InvalidRefreshToken()
        }
        return ApiResponse(data = RefreshResponseDto(jwtTokenProvider.issueAccessToken(user.id, user.email)))
    }

    fun revoke(token: String?) {
        if (token != null && tokenPattern.matches(token)) refreshTokenRepository.delete(token)
    }
}
