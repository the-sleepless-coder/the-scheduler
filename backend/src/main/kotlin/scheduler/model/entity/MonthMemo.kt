package scheduler.model.entity

import com.fasterxml.jackson.annotation.JsonFormat
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.LocalDateTime
import scheduler.support.utcNow

@Entity
@Table(name = "month_memos")
class MonthMemo : OwnedRecord() {
    @Column(name = "month", nullable = false, length = 7)
    var month: String = ""

    @Column(name = "date", nullable = false, length = 10)
    var date: String = ""

    @Column(name = "category", nullable = false, length = 50)
    var category: String = ""

    @Column(name = "content", nullable = false, columnDefinition = "text")
    var content: String = ""

    @Column(name = "updatedAt", nullable = false, columnDefinition = "datetime(6)")
    @get:JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    var updatedAt: LocalDateTime = createdAt

    @PreUpdate
    fun markUpdated() {
        updatedAt = utcNow()
    }
}
