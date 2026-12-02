package scheduler.model.entity

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import scheduler.support.utcNow

@Entity
@Table(name = "tasks")
class Task : OwnedRecord() {
    @Column(name = "title", nullable = false)
    var title: String = ""

    @Column(name = "category", length = 50)
    var category: String? = null

    @Column(name = "date", nullable = false)
    var date: LocalDate = LocalDate.ofEpochDay(0)

    @Column(name = "completed", nullable = false, columnDefinition = "tinyint")
    @JdbcTypeCode(SqlTypes.TINYINT)
    var completed: Boolean = false

    @Column(name = "memo", columnDefinition = "text")
    var memo: String? = null

    @Column(name = "subItemId")
    var subItemId: Int? = null

    @Column(name = "parentTaskId")
    var parentTaskId: Int? = null

    @Column(name = "position", nullable = false)
    var position: Int = 0

    @Column(name = "isChore", nullable = false, columnDefinition = "tinyint")
    @get:JsonProperty("isChore")
    @JdbcTypeCode(SqlTypes.TINYINT)
    var isChore: Boolean = false

    @Column(name = "highPriority", nullable = false, columnDefinition = "tinyint")
    @JdbcTypeCode(SqlTypes.TINYINT)
    var highPriority: Boolean = false

    @Column(name = "top3Order")
    var top3Order: Byte? = null

    @Column(name = "recurringId")
    var recurringId: Int? = null

    @Column(name = "weekItemId")
    var weekItemId: Int? = null

    @Column(name = "periodItemId")
    var periodItemId: Int? = null

    @Column(name = "startTime", length = 5)
    var startTime: String? = null

    @Column(name = "endTime", length = 5)
    var endTime: String? = null

    @Column(name = "updatedAt", nullable = false, columnDefinition = "datetime(6)")
    @get:JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    var updatedAt: LocalDateTime = createdAt

    @PreUpdate
    fun markUpdated() {
        updatedAt = utcNow()
    }
}
