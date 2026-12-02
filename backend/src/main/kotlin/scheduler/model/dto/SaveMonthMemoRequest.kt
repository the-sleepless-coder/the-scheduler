package scheduler.model.dto

import jakarta.validation.constraints.Pattern
import org.hibernate.validator.constraints.CodePointLength

data class SaveMonthMemoRequest(
    @field:Pattern(regexp = DATE_PATTERN, message = "date must match YYYY-MM-DD")
    val date: String,

    @field:CodePointLength(max = 50, message = "category must be shorter than or equal to 50 characters")
    val category: String,

    @field:CodePointLength(max = 20000, message = "content must be shorter than or equal to 20000 characters")
    val content: String,

    val id: Int? = null,
)
