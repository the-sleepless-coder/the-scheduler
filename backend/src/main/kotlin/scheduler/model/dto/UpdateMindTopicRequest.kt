package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import org.hibernate.validator.constraints.CodePointLength

class UpdateMindTopicRequest {
    @field:CodePointLength(max = 100, message = "name must be shorter than or equal to 100 characters")
    var name: String? = null

    @get:JsonProperty("isFolder")
    @set:JsonSetter("isFolder")
    var isFolder: Boolean? = null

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
