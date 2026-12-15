package scheduler.model.entity

import com.fasterxml.jackson.annotation.JsonIgnore
import jakarta.persistence.*
import java.time.LocalDateTime
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import scheduler.support.utcNow

@Entity
@Table(
    name = "user_social_accounts",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_social_identity", columnNames = ["provider", "providerUserId"]),
        UniqueConstraint(name = "uk_user_social_provider", columnNames = ["userId", "provider"]),
    ],
)
class UserSocialAccount(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "userId", nullable = false)
    @get:JsonIgnore
    var user: User,

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "provider", nullable = false, length = 20)
    var provider: SocialProvider,

    @Column(name = "providerUserId", nullable = false, length = 255)
    var providerUserId: String,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Int = 0

    @Column(name = "createdAt", nullable = false, columnDefinition = "datetime(6)")
    var createdAt: LocalDateTime = utcNow()

    @Column(name = "deletedAt", columnDefinition = "datetime(6)")
    var deletedAt: LocalDateTime? = null
}
