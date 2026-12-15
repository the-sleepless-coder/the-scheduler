package scheduler.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import scheduler.model.entity.SocialProvider
import scheduler.model.entity.UserSocialAccount

interface UserSocialAccountRepository : JpaRepository<UserSocialAccount, Int> {
    // Include inactive links when checking uniqueness; never reassign an old identity to another user.
    @Query("select s from UserSocialAccount s join fetch s.user where s.provider = :provider and s.providerUserId = :subject")
    fun findIdentity(@Param("provider") provider: SocialProvider, @Param("subject") subject: String): UserSocialAccount?

    fun existsByUserIdAndProvider(userId: Int, provider: SocialProvider): Boolean
    fun existsByUserIdAndProviderAndDeletedAtIsNull(userId: Int, provider: SocialProvider): Boolean
}
