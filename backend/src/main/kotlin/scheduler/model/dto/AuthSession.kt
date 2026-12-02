package scheduler.model.dto

import com.fasterxml.jackson.annotation.JsonIgnore

// 서비스와 컨트롤러 사이에서만 사용한다. 토큰이 toString이나 JSON 본문에 노출되지 않게 한다.
class AuthSession(
    val accessToken: String,
    val user: UserInfoDto,
    @get:JsonIgnore val refreshToken: String,
)
