package scheduler.model.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "week_items")
class WeekItem : OwnedRecord() {
    @Column(name = "weekStart", nullable = false)
    var weekStart: LocalDate = LocalDate.ofEpochDay(0)

    @Column(name = "title", nullable = false)
    var title: String = ""

    @Column(name = "category", length = 50)
    var category: String? = null

    @Column(name = "days", length = 20)
    var days: String? = null
}
