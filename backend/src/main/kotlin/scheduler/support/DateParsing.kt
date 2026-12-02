package scheduler.support

import java.time.YearMonth
import scheduler.exception.BadRequest

fun queryMonth(month: String): YearMonth = try {
    YearMonth.parse(month)
} catch (_: java.time.DateTimeException) {
    throw BadRequest("month must be a valid month")
}
