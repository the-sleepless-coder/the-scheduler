package scheduler.model.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank

data class LoginRequest(
    @field:NotBlank(message = "email must not be blank")
    @field:Email(message = "email must be an email")
    val email: String,

    @field:NotBlank(message = "password must not be blank")
    val password: String,
)
