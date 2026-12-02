package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.OptBoolean
import jakarta.validation.constraints.Pattern
import java.time.LocalDate
import org.hibernate.validator.constraints.CodePointLength

data class CreateTaskRequest(
    @field:CodePointLength(max = 200, message = "title must be shorter than or equal to 200 characters")
    val title: String,

    @field:JsonFormat(shape = JsonFormat.Shape.STRING, lenient = OptBoolean.FALSE)
    val date: LocalDate,

    @field:CodePointLength(max = 50, message = "category must be shorter than or equal to 50 characters")
    val category: String? = null,

    @field:Pattern(regexp = TIME_PATTERN, message = "startTime must match HH:mm")
    val startTime: String? = null,

    @field:Pattern(regexp = TIME_PATTERN, message = "endTime must match HH:mm")
    val endTime: String? = null,

    val parentTaskId: Int? = null,
)
