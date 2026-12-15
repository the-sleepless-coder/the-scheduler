package scheduler.model.entity

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonIgnore
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Enumerated
import jakarta.persistence.EnumType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.LocalDateTime
import scheduler.support.utcNow

@Entity
@Table(name = "users")
class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Int = 0

    @Column(name = "createdAt", nullable = false, columnDefinition = "datetime(6)")
    @get:JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    var createdAt: LocalDateTime = utcNow()

    @Column(name = "deletedAt", columnDefinition = "datetime(6)")
    @get:JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    var deletedAt: LocalDateTime? = null

    @Column(name = "email", nullable = false, unique = true)
    var email: String = ""

    @Column(name = "password")
    @get:JsonIgnore
    var password: String? = null

    @Column(name = "name", nullable = false)
    var name: String = ""

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    var role: UserRole = UserRole.USER

    @Enumerated(EnumType.STRING)
    @Column(name = "tier", nullable = false, length = 20)
    var tier: UserTier = UserTier.FREE

    @Column(name = "updatedAt", nullable = false, columnDefinition = "datetime(6)")
    @get:JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    var updatedAt: LocalDateTime = createdAt

    @PreUpdate
    fun markUpdated() {
        updatedAt = utcNow()
    }
}
