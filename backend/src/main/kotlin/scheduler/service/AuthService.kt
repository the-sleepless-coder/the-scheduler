package scheduler.service

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import scheduler.exception.EmailAlreadyExists
import scheduler.exception.InvalidCurrentPassword
import scheduler.exception.LoginRequired
import scheduler.exception.Unauthorized
import scheduler.model.ApiResponse
import scheduler.model.dto.*
import scheduler.model.entity.User
import scheduler.repository.UserRepository
import scheduler.support.JwtTokenProvider

@Service
@Transactional
class AuthService(
    private val userRepository: UserRepository,
    private val authenticationManager: AuthenticationManager,
    private val passwordEncoder: PasswordEncoder,
    private val jwtTokenProvider: JwtTokenProvider,
    private val refreshTokenService: RefreshTokenService,
) {
    fun register(request: RegisterRequest, currentRefreshToken: String? = null): AuthSession {
        if (userRepository.findByEmailAndDeletedAtIsNull(request.email) != null) throw EmailAlreadyExists()
        val user = try {
            userRepository.saveAndFlush(User().apply {
                email = request.email
                password = hash(request.password)
                name = request.name
            })
        } catch (e: DataIntegrityViolationException) {
            throw EmailAlreadyExists()
        }

        return AuthSession(
            accessToken = jwtTokenProvider.issueAccessToken(id = user.id, email = user.email),
            user = UserInfoDto(id = user.id, email = user.email, username = user.name),
            refreshToken = refreshTokenService.issue(user.id, currentRefreshToken),
        )
    }

    @Transactional(readOnly = true)
    fun login(request: LoginRequest, currentRefreshToken: String? = null): AuthSession {
        val authentication = try {
            authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email, request.password),
            )
        } catch (e: BadCredentialsException) {
            throw Unauthorized()
        }
        // principal, credentials (주체, 비밀번호)를 통해 인증
        // principal -> customUserDetails로 다운캐스팅.
        val user = authentication.principal as CustomUserDetails

        return AuthSession(
            accessToken = jwtTokenProvider.issueAccessToken(id = user.id, email = user.email),
            user = UserInfoDto(
                id = user.id,
                email = user.email,
                username = user.name,
            ),
            refreshToken = refreshTokenService.issue(user.id, currentRefreshToken),
        )
    }

    fun changePassword(userId: Int, request: ChangePasswordRequest): ApiResponse<ChangePasswordResponseDto> {
        val user = userRepository.lockActive(userId) ?: throw LoginRequired()
        if (!passwordEncoder.matches(request.currentPassword, user.password)) throw InvalidCurrentPassword()
        user.password = hash(request.newPassword)
        return ApiResponse(data = ChangePasswordResponseDto(ok = true))
    }

    private fun hash(password: String): String = checkNotNull(passwordEncoder.encode(password))
}
