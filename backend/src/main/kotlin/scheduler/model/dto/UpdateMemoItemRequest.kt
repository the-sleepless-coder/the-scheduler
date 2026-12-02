package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import jakarta.validation.constraints.Min
import org.hibernate.validator.constraints.CodePointLength

class UpdateMemoItemRequest {
    @field:CodePointLength(max = 200, message = "text must be shorter than or equal to 200 characters")
    var text: String? = null

    var assigned: Boolean? = null
    var completed: Boolean? = null

    @field:Min(value = 0, message = "position must not be less than 0")
    var position: Int? = null

    @get:JsonIgnore
    var contentProvided: Boolean = false
        private set

    @field:CodePointLength(max = 20000, message = "content must be shorter than or equal to 20000 characters")
    @set:JsonSetter(value = "content", nulls = Nulls.SET)
    var content: String? = null
        set(value) {
            field = value
            contentProvided = true
        }
}
