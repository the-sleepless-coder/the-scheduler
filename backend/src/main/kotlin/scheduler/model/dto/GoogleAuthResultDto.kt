package scheduler.model.dto

enum class GoogleAuthStatus {
    LOGIN_READY, SIGNUP_REQUIRED, LINK_REQUIRED, LINK_CONFIRMATION_REQUIRED,
}

data class GoogleAuthResultDto(
    val status: GoogleAuthStatus,
    val email: String,
    val name: String?,
)
