package scheduler.model.dto

import jakarta.validation.constraints.NotBlank

data class GoogleLinkStartRequest(
    @field:NotBlank val currentPassword: String,
)
