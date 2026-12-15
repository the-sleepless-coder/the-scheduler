package scheduler.service

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import scheduler.exception.*
import scheduler.model.dto.*
import scheduler.model.entity.SocialProvider
import scheduler.model.entity.User
import scheduler.model.entity.UserSocialAccount
import scheduler.repository.UserRepository
import scheduler.repository.UserSocialAccountRepository
import scheduler.support.GoogleFlowPurpose
import scheduler.support.PendingGoogleAuthentication

@Service
@Transactional
class GoogleAuthService(
    private val users: UserRepository,
    private val socialAccounts: UserSocialAccountRepository,
    private val authenticationManager: AuthenticationManager,
    private val authSessions: AuthSessionService,
) {
    @Transactional(readOnly = true)
    fun connection(userId: Int, enabled: Boolean): GoogleConnectionDto {
        val user = users.findByIdAndDeletedAtIsNull(userId) ?: throw LoginRequired()
        return GoogleConnectionDto(enabled,
            socialAccounts.existsByUserIdAndProviderAndDeletedAtIsNull(userId, SocialProvider.GOOGLE), user.password != null)
    }

    @Transactional(readOnly = true)
    fun result(pending: PendingGoogleAuthentication): GoogleAuthResultDto {
        val identity = pending.identity
        val status = if (pending.purpose == GoogleFlowPurpose.LINK) {
            users.findByIdAndDeletedAtIsNull(pending.userId ?: throw InvalidGoogleFlow()) ?: throw InvalidGoogleFlow()
            GoogleAuthStatus.LINK_CONFIRMATION_REQUIRED
        } else {
            val link = socialAccounts.findIdentity(SocialProvider.GOOGLE, identity.providerUserId)
            when {
                link != null -> {
                    if (link.deletedAt != null || link.user.deletedAt != null) throw InvalidGoogleFlow()
                    GoogleAuthStatus.LOGIN_READY
                }
                users.existsByEmail(identity.email) -> GoogleAuthStatus.LINK_REQUIRED
                else -> GoogleAuthStatus.SIGNUP_REQUIRED
            }
        }
        return GoogleAuthResultDto(status, identity.email, identity.name)
    }

    @Transactional(readOnly = true)
    fun login(identity: GoogleIdentityDto, currentRefreshToken: String?): AuthSession {
        val link = socialAccounts.findIdentity(SocialProvider.GOOGLE, identity.providerUserId)
            ?: if (users.existsByEmail(identity.email)) throw GoogleLinkRequired() else throw GoogleSignupRequired()
        val user = link.user
        if (link.deletedAt != null || user.deletedAt != null) throw InvalidGoogleFlow()
        return authSessions.issue(user.id, user.email, user.name, currentRefreshToken)
    }

    fun signup(identity: GoogleIdentityDto, request: GoogleSignupRequest, currentRefreshToken: String?): AuthSession {
        if (!request.agreeGoogleLink) throw BadRequest("Google 계정 연결에 동의해주세요.")
        if (users.existsByEmail(identity.email)) throw GoogleLinkRequired()
        if (socialAccounts.findIdentity(SocialProvider.GOOGLE, identity.providerUserId) != null) throw SocialAccountConflict()
        val user = try {
            val created = users.saveAndFlush(User().apply { email = identity.email; name = request.name })
            socialAccounts.saveAndFlush(UserSocialAccount(created, SocialProvider.GOOGLE, identity.providerUserId))
            created
        } catch (_: DataIntegrityViolationException) {
            throw SocialAccountConflict()
        }
        return authSessions.issue(user.id, user.email, user.name, currentRefreshToken)
    }

    @Transactional(readOnly = true)
    fun verifyLinkStart(userId: Int, request: GoogleLinkStartRequest) {
        val user = users.findByIdAndDeletedAtIsNull(userId) ?: throw LoginRequired()
        if (socialAccounts.existsByUserIdAndProvider(userId, SocialProvider.GOOGLE)) throw SocialAccountConflict()
        val authentication = try {
            authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(user.email, request.currentPassword))
        } catch (_: BadCredentialsException) {
            throw InvalidCurrentPassword()
        }
        if ((authentication.principal as CustomUserDetails).id != userId) throw InvalidGoogleFlow()
    }

    fun link(userId: Int, identity: GoogleIdentityDto, request: GoogleLinkRequest) {
        if (!request.agreeGoogleLink) throw BadRequest("Google 계정 연결에 동의해주세요.")
        val user = users.lockActive(userId) ?: throw LoginRequired()
        if (socialAccounts.findIdentity(SocialProvider.GOOGLE, identity.providerUserId) != null ||
            socialAccounts.existsByUserIdAndProvider(userId, SocialProvider.GOOGLE)) throw SocialAccountConflict()
        try {
            socialAccounts.saveAndFlush(UserSocialAccount(user, SocialProvider.GOOGLE, identity.providerUserId))
        } catch (_: DataIntegrityViolationException) {
            throw SocialAccountConflict()
        }
    }
}
