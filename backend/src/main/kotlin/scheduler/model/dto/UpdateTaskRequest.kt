package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import com.fasterxml.jackson.annotation.OptBoolean
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import java.time.LocalDate
import org.hibernate.validator.constraints.CodePointLength

class UpdateTaskRequest {
    @field:CodePointLength(max = 200, message = "title must be shorter than or equal to 200 characters")
    var title: String? = null

    @field:JsonFormat(shape = JsonFormat.Shape.STRING, lenient = OptBoolean.FALSE)
    var date: LocalDate? = null

    var completed: Boolean? = null
    var highPriority: Boolean? = null

    @field:Min(value = 0, message = "position must not be less than 0")
    var position: Int? = null

    @get:JsonIgnore
    var categoryProvided: Boolean = false
        private set

    @field:CodePointLength(max = 50, message = "category must be shorter than or equal to 50 characters")
    @set:JsonSetter(value = "category", nulls = Nulls.SET)
    var category: String? = null
        set(value) {
            field = value
            categoryProvided = true
        }

    @get:JsonIgnore
    var isChoreProvided: Boolean = false
        private set

    @get:JsonProperty("isChore")
    @set:JsonSetter(value = "isChore", nulls = Nulls.SET)
    var isChore: Boolean? = null
        set(value) {
            field = value
            isChoreProvided = true
        }

    @get:JsonIgnore
    var top3OrderProvided: Boolean = false
        private set

    @field:Min(value = 1, message = "top3Order must not be less than 1")
    @field:Max(value = 10, message = "top3Order must not be greater than 10")
    @set:JsonSetter(value = "top3Order", nulls = Nulls.SET)
    var top3Order: Int? = null
        set(value) {
            field = value
            top3OrderProvided = true
        }

    @get:JsonIgnore
    var startTimeProvided: Boolean = false
        private set

    @field:Pattern(regexp = TIME_PATTERN, message = "startTime must match HH:mm")
    @set:JsonSetter(value = "startTime", nulls = Nulls.SET)
    var startTime: String? = null
        set(value) {
            field = value
            startTimeProvided = true
        }

    @get:JsonIgnore
    var endTimeProvided: Boolean = false
        private set

    @field:Pattern(regexp = TIME_PATTERN, message = "endTime must match HH:mm")
    @set:JsonSetter(value = "endTime", nulls = Nulls.SET)
    var endTime: String? = null
        set(value) {
            field = value
            endTimeProvided = true
        }

    @get:JsonIgnore
    var memoProvided: Boolean = false
        private set

    @field:CodePointLength(max = 10000, message = "memo must be shorter than or equal to 10000 characters")
    @set:JsonSetter(value = "memo", nulls = Nulls.SET)
    var memo: String? = null
        set(value) {
            field = value
            memoProvided = true
        }

    @get:JsonIgnore
    var subItemIdProvided: Boolean = false
        private set

    @set:JsonSetter(value = "subItemId", nulls = Nulls.SET)
    var subItemId: Int? = null
        set(value) {
            field = value
            subItemIdProvided = true
        }
}
