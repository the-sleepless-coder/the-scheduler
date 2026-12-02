package scheduler.model.entity

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

@Entity
@Table(name = "mind_topics")
class MindTopic : OwnedRecord() {
    @Column(name = "month", nullable = false, length = 10)
    var month: String = ""

    @Column(name = "name", nullable = false, length = 100)
    var name: String = ""

    @Column(name = "isFolder", nullable = false, columnDefinition = "tinyint")
    @get:JsonProperty("isFolder")
    @JdbcTypeCode(SqlTypes.TINYINT)
    var isFolder: Boolean = false

    @Column(name = "content", columnDefinition = "text")
    var content: String? = null
}
