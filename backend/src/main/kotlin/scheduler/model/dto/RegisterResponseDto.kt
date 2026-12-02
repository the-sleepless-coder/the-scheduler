package scheduler.model.dto

data class RegisterResponseDto(
    val accessToken: String,
    val user: UserInfoDto,
)
