package scheduler.model.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "memo_item_logs")
class MemoItemLog : OwnedRecord() {
    @Column(name = "memoItemId", nullable = false)
    var memoItemId: Int = 0

    @Column(name = "date", nullable = false)
    var date: LocalDate = LocalDate.ofEpochDay(0)

    @Column(name = "label", nullable = false, length = 100)
    var label: String = ""

    @Column(name = "count", nullable = false)
    var count: Int = 1

    @Column(name = "unit", nullable = false, length = 20)
    var unit: String = "개"
}
