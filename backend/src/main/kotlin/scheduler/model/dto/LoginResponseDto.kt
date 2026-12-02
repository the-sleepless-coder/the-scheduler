package scheduler.model.dto

data class LoginResponseDto(
    val accessToken: String,
    val user: UserInfoDto,
)
