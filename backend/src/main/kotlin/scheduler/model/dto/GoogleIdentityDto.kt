package scheduler.model.dto

import java.io.Serializable

// Server-side claims from a verified Google ID token, never a request body.
class GoogleIdentityDto(
    val providerUserId: String,
    val email: String,
    val name: String?,
) : Serializable
