package scheduler.model.dto

import jakarta.validation.constraints.NotBlank
import org.hibernate.validator.constraints.CodePointLength

data class ChangePasswordRequest(
    @field:NotBlank(message = "currentPassword must not be blank")
    val currentPassword: String,

    @field:NotBlank(message = "newPassword must not be blank")
    @field:CodePointLength(min = 8, message = "비밀번호는 8자 이상이어야 합니다.")
    val newPassword: String,
)
