package scheduler.model.dto

import jakarta.validation.constraints.Pattern
import org.hibernate.validator.constraints.CodePointLength

data class CreateMindTopicRequest(
    @field:Pattern(regexp = TOPIC_KEY_PATTERN, message = "month must match YYYY-MM or YYYY-MM-DD")
    val month: String,

    @field:CodePointLength(max = 100, message = "name must be shorter than or equal to 100 characters")
    val name: String,
)
