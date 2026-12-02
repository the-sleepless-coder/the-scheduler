package scheduler.model.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import org.hibernate.validator.constraints.CodePointLength

data class RegisterRequest(
    @field:NotBlank(message = "email must not be blank")
    @field:Email(message = "email must be an email")
    val email: String,

    @field:NotBlank(message = "password must not be blank")
    @field:CodePointLength(min = 8, message = "비밀번호는 8자 이상이어야 합니다.")
    val password: String,

    @field:NotBlank(message = "name must not be blank")
    @field:CodePointLength(min = 1, max = 30, message = "이름은 1자 이상 30자 이하여야 합니다.")
    val name: String,
)
