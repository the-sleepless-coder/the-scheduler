package scheduler.model.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "hidden_folders")
class HiddenFolder : OwnedRecord() {
    @Column(name = "month", nullable = false, length = 7)
    var month: String = ""

    @Column(name = "category", nullable = false, length = 50)
    var category: String = ""
}
