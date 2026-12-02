package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import jakarta.validation.constraints.Pattern
import org.hibernate.validator.constraints.CodePointLength

data class CopyMemoItemsRequest(
    @field:Pattern(regexp = MONTH_PATTERN, message = "month must match YYYY-MM")
    val month: String,

    @field:CodePointLength(max = 50, message = "category must be shorter than or equal to 50 characters")
    val category: String? = null,

    val excludeCompleted: Boolean? = null,

    @param:JsonSetter(contentNulls = Nulls.FAIL)
    val itemIds: List<Int>? = null,
)
