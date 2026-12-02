package scheduler.model.dto

import org.hibernate.validator.constraints.CodePointLength

data class CreateRecurringItemRequest(
    @field:CodePointLength(max = 200, message = "title must be shorter than or equal to 200 characters")
    val title: String,

    @field:CodePointLength(max = 50, message = "category must be shorter than or equal to 50 characters")
    val category: String? = null,
)
