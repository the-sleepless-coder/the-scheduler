package scheduler.model.entity

import com.fasterxml.jackson.annotation.JsonFormat
import jakarta.persistence.Column
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.MappedSuperclass
import java.time.LocalDateTime
import scheduler.support.utcNow

@MappedSuperclass
abstract class Record {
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
}
