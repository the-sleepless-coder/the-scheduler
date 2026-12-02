package scheduler.model.entity

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonIgnore
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.LocalDateTime
import scheduler.support.utcNow

@Entity
@Table(name = "users")
class User : Record() {
    @Column(name = "email", nullable = false, unique = true)
    var email: String = ""

    @Column(name = "password", nullable = false)
    @get:JsonIgnore
    var password: String = ""

    @Column(name = "name", nullable = false)
    var name: String = ""

    @Column(name = "updatedAt", nullable = false, columnDefinition = "datetime(6)")
    @get:JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    var updatedAt: LocalDateTime = createdAt

    @PreUpdate
    fun markUpdated() {
        updatedAt = utcNow()
    }
}
