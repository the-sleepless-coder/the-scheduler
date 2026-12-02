package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.OptBoolean
import jakarta.validation.constraints.Min
import java.time.LocalDate
import org.hibernate.validator.constraints.CodePointLength

data class CreateMemoItemLogRequest(
    val memoItemId: Int,

    @field:JsonFormat(shape = JsonFormat.Shape.STRING, lenient = OptBoolean.FALSE)
    val date: LocalDate,

    @field:CodePointLength(max = 100, message = "label must be shorter than or equal to 100 characters")
    val label: String,

    @field:Min(value = 1, message = "count must not be less than 1")
    val count: Int,

    @field:CodePointLength(max = 20, message = "unit must be shorter than or equal to 20 characters")
    val unit: String,
)
