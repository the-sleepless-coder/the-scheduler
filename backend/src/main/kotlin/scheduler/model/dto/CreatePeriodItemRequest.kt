package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.OptBoolean
import java.time.LocalDate
import org.hibernate.validator.constraints.CodePointLength

data class CreatePeriodItemRequest(
    @field:JsonFormat(shape = JsonFormat.Shape.STRING, lenient = OptBoolean.FALSE)
    val startDate: LocalDate,

    @field:JsonFormat(shape = JsonFormat.Shape.STRING, lenient = OptBoolean.FALSE)
    val endDate: LocalDate,

    @field:CodePointLength(max = 200, message = "title must be shorter than or equal to 200 characters")
    val title: String,

    @field:CodePointLength(max = 50, message = "category must be shorter than or equal to 50 characters")
    val category: String? = null,
)
