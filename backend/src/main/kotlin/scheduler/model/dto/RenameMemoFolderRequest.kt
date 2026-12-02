package scheduler.model.dto

import jakarta.validation.constraints.Pattern
import org.hibernate.validator.constraints.CodePointLength

data class RenameMemoFolderRequest(
    @field:Pattern(regexp = MONTH_PATTERN, message = "month must match YYYY-MM")
    val month: String,

    @field:CodePointLength(max = 50, message = "from must be shorter than or equal to 50 characters")
    val from: String,

    @field:CodePointLength(max = 50, message = "to must be shorter than or equal to 50 characters")
    val to: String,
)
