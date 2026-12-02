package scheduler.model.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

@Entity
@Table(name = "memo_items")
class MemoItem : OwnedRecord() {
    @Column(name = "month", nullable = false, length = 7)
    var month: String = ""

    @Column(name = "category", nullable = false, length = 50)
    var category: String = ""

    @Column(name = "text", nullable = false, length = 200)
    var text: String = ""

    @Column(name = "parentId")
    var parentId: Int? = null

    @Column(name = "content", columnDefinition = "text")
    var content: String? = null

    @Column(name = "assigned", nullable = false, columnDefinition = "tinyint")
    @JdbcTypeCode(SqlTypes.TINYINT)
    var assigned: Boolean = false

    @Column(name = "completed", nullable = false, columnDefinition = "tinyint")
    @JdbcTypeCode(SqlTypes.TINYINT)
    var completed: Boolean = false

    @Column(name = "position", nullable = false)
    var position: Int = 0
}
