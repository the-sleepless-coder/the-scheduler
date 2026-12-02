package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.OptBoolean
import jakarta.validation.constraints.Pattern
import java.time.LocalDate
import org.hibernate.validator.constraints.CodePointLength

data class CreateWeekItemRequest(
    @field:JsonFormat(shape = JsonFormat.Shape.STRING, lenient = OptBoolean.FALSE)
    val weekStart: LocalDate,

    @field:CodePointLength(max = 200, message = "title must be shorter than or equal to 200 characters")
    val title: String,

    @field:CodePointLength(max = 50, message = "category must be shorter than or equal to 50 characters")
    val category: String? = null,

    @field:Pattern(regexp = DAYS_PATTERN, message = "days must be a comma-separated list of weekdays from 0 to 6")
    val days: String? = null,
)
