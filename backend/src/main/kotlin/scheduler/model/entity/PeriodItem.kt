package scheduler.model.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "period_items")
class PeriodItem : OwnedRecord() {
    @Column(name = "startDate", nullable = false)
    var startDate: LocalDate = LocalDate.ofEpochDay(0)

    @Column(name = "endDate", nullable = false)
    var endDate: LocalDate = LocalDate.ofEpochDay(0)

    @Column(name = "title", nullable = false)
    var title: String = ""

    @Column(name = "category", length = 50)
    var category: String? = null
}
