package scheduler.model.dto

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import org.hibernate.validator.constraints.CodePointLength

data class GoogleSignupRequest(
    @field:NotBlank
    @field:CodePointLength(min = 1, max = 30)
    val name: String,
    @field:AssertTrue(message = "Google 계정 연결에 동의해주세요.")
    val agreeGoogleLink: Boolean,
)
