package scheduler.model

import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime

data class ApiResponse<T>(
    @field:Schema(description = "응답 코드")
    val code: Int? = 200,
    @field:Schema(description = "응답 메시지")
    val message: String? = "SUCCESS",
    @field:Schema(description = "응답 시간")
    val timestamp: LocalDateTime = LocalDateTime.now(),
    @field:Schema(description = "응답 데이터")
    val data: T? = null,
)
