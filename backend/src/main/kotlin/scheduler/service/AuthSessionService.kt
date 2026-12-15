package scheduler.service

import org.springframework.stereotype.Service
import scheduler.model.dto.AuthSession
import scheduler.model.dto.UserInfoDto
import scheduler.support.JwtTokenProvider

@Service
class AuthSessionService(
    private val jwtTokenProvider: JwtTokenProvider,
    private val refreshTokenService: RefreshTokenService,
) {
    fun issue(id: Int, email: String, name: String, currentRefreshToken: String?): AuthSession = AuthSession(
        accessToken = jwtTokenProvider.issueAccessToken(id, email),
        user = UserInfoDto(id = id, email = email, username = name),
        refreshToken = refreshTokenService.issue(id, currentRefreshToken),
    )
}
