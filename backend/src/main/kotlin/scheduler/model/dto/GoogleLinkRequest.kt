package scheduler.model.dto

import jakarta.validation.constraints.AssertTrue

data class GoogleLinkRequest(
    @field:AssertTrue(message = "Google 계정 연결에 동의해주세요.")
    val agreeGoogleLink: Boolean,
)
