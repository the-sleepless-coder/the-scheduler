package scheduler.support

import java.time.LocalDateTime
import java.time.ZoneOffset

internal fun utcNow(): LocalDateTime = LocalDateTime.now(ZoneOffset.UTC).let {
    it.withNano(it.nano / 1_000_000 * 1_000_000)
}
