package scheduler.model.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "recurring_items")
class RecurringItem : OwnedRecord() {
    @Column(name = "title", nullable = false)
    var title: String = ""

    @Column(name = "category", length = 50)
    var category: String? = null
}
