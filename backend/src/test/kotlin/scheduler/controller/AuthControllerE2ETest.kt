package scheduler.controller

import com.nimbusds.jose.JWSObject
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.Cookie
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.HexFormat
import java.util.concurrent.TimeUnit
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockHttpServletResponse
import scheduler.E2ETest

class AuthControllerE2ETest : E2ETest() {
    init {
        given("회원가입 요청의 관리 권한과 상품 등급") {
            `when`("사용자가 ADMIN과 PRO를 요청 본문에 넣어 가입하면") {
                then("요청값을 사용하지 않고 서버 기본값 USER와 FREE를 저장한다") {
                    // act
                    val response = callResponse("POST", "/auth/register", body =
                        """{"email":"role-injection@example.com","password":"strong-fixture-password","name":"Role owner","role":"ADMIN","tier":"PRO"}""")
                    val body = json.readTree(response.contentAsString)
                    val access = body["data"]["accessToken"].asString()
                    val id = body["data"]["user"]["id"].intValue()

                    // assert
                    response.status shouldBe 201
                    body shouldBe parsed("""{"code":201,"message":"SUCCESS","timestamp":"${body["timestamp"].asString()}",
                        "data":{"accessToken":"$access","user":{"id":$id,"email":"role-injection@example.com","username":"Role owner"}}}""")
                    jdbc.queryForMap("select role, tier from users where id=?", id) shouldBe
                        mapOf("role" to "USER", "tier" to "FREE")
                }
            }

            `when`("서버에서 ADMIN과 PRO로 설정한 기존 회원이 로그인하면") {
                then("문자열 enum 값을 읽어 로그인하고 기존 역할과 등급을 유지한다") {
                    // arrange
                    val user = createUser("admin-pro@example.com")
                    jdbc.update("update users set role='ADMIN', tier='PRO' where id=?", user.id)

                    // act
                    val response = login("admin-pro@example.com")
                    val body = json.readTree(response.contentAsString)
                    val access = body["data"]["accessToken"].asString()

                    // assert
                    response.status shouldBe 200
                    body shouldBe parsed("""{"code":200,"message":"SUCCESS","timestamp":"${body["timestamp"].asString()}",
                        "data":{"accessToken":"$access","user":{"id":${user.id},"email":"admin-pro@example.com","username":"Test user"}}}""")
                    jdbc.queryForMap("select role, tier from users where id=?", user.id) shouldBe
                        mapOf("role" to "ADMIN", "tier" to "PRO")
                }
            }
        }

        given("로그인에 성공한 사용자") {
            `when`("로그인 응답을 받으면") {
                then("원문은 보안 쿠키로만 전달하고 Redis에는 해시 키와 사용자 ID를 TTL과 함께 저장한다") {
                    // arrange
                    val user = createUser("refresh-owner@example.com")

                    // act
                    val response = login("refresh-owner@example.com")
                    val body = json.readTree(response.contentAsString)
                    val cookie = checkNotNull(response.getCookie("refreshToken"))
                    val key = key(cookie.value)
                    val access = body["data"]["accessToken"].asString()
                    val claims = JWSObject.parse(access).payload.toJSONObject()

                    // assert
                    response.status shouldBe 200
                    body shouldBe parsed("""{"code":200,"message":"SUCCESS","timestamp":"${body["timestamp"].asString()}",
                        "data":{"accessToken":"$access","user":{"id":${user.id},"email":"refresh-owner@example.com","username":"Test user"}}}""")
                    Regex("[A-Za-z0-9_-]{43}").matches(cookie.value) shouldBe true
                    cookie.isHttpOnly shouldBe true
                    cookie.secure shouldBe true
                    cookie.path shouldBe "/api/auth"
                    cookie.maxAge shouldBe 1209600
                    cookie.getAttribute("SameSite") shouldBe "Lax"
                    response.getHeader(HttpHeaders.CACHE_CONTROL) shouldBe "no-store"
                    redis.opsForValue().get(key) shouldBe user.id.toString()
                    redis.hasKey("refreshToken:${cookie.value}") shouldBe false
                    (redis.getExpire(key, TimeUnit.SECONDS) in 1209590L..1209600L) shouldBe true
                    ((claims["exp"] as Number).toLong() - (claims["iat"] as Number).toLong()) shouldBe 900L
                }
            }

            `when`("잘못된 Access Token과 다른 사용자 ID를 함께 보내 재발급하면") {
                then("Access Token 검사와 요청의 사용자 ID에 의존하지 않고 쿠키 소유자의 JWT를 반환한다") {
                    // arrange
                    val user = createUser("cookie-owner@example.com")
                    val other = createUser("other-owner@example.com")
                    val cookie = checkNotNull(login("cookie-owner@example.com").getCookie("refreshToken"))

                    // act
                    val response = callResponse("POST", "/auth/refresh", token = "expired-or-invalid",
                        body = """{"userId":${other.id}}""", cookies = listOf(cookie))
                    val body = json.readTree(response.contentAsString)
                    val access = body["data"]["accessToken"].asString()
                    val claims = JWSObject.parse(access).payload.toJSONObject()
                    val tasks = callResponse("GET", "/tasks?date=2026-11-03", access)

                    // assert
                    response.status shouldBe 200
                    body shouldBe parsed("""{"code":200,"message":"SUCCESS","timestamp":"${body["timestamp"].asString()}",
                        "data":{"accessToken":"$access"}}""")
                    claims["sub"].toString() shouldBe user.id.toString()
                    claims["email"] shouldBe "cookie-owner@example.com"
                    tasks.status shouldBe 200
                    json.readTree(tasks.contentAsString) shouldBe parsed("[]")
                    response.getHeader(HttpHeaders.SET_COOKIE) shouldBe null
                }
            }
        }

        given("유효한 Refresh Token이 없는 요청") {
            for (kind in listOf("missing", "unknown", "stored-hash", "expired", "deleted-user")) {
                `when`("$kind 토큰으로 재발급하면") {
                    then("401 응답과 만료 쿠키를 반환한다") {
                        // arrange
                        val user = createUser("invalid-$kind@example.com")
                        val original = checkNotNull(login("invalid-$kind@example.com").getCookie("refreshToken"))
                        val token = when (kind) {
                            "missing" -> null
                            "unknown" -> "x".repeat(43)
                            "stored-hash" -> key(original.value).removePrefix("refreshToken:")
                            else -> original.value
                        }
                        if (kind == "expired") redis.expire(key(original.value), java.time.Duration.ZERO)
                        if (kind == "deleted-user") jdbc.update("update users set deletedAt=current_timestamp where id=?", user.id)

                        // act
                        val response = callResponse("POST", "/auth/refresh",
                            cookies = token?.let { listOf(Cookie("refreshToken", it)) } ?: emptyList())
                        val body = json.readTree(response.contentAsString)

                        // assert
                        response.status shouldBe 401
                        body shouldBe parsed("""{"code":401,"message":"Refresh Token이 유효하지 않거나 만료되었습니다.",
                            "timestamp":"${body["timestamp"].asString()}","data":null}""")
                        checkNotNull(response.getCookie("refreshToken")).maxAge shouldBe 0
                        if (kind == "deleted-user") redis.hasKey(key(original.value)) shouldBe false
                    }
                }
            }
        }

        given("브라우저에 Refresh Token이 저장되어 있는 경우") {
            `when`("로그아웃하면") {
                then("Redis 기록과 쿠키를 삭제하고 기존 Refresh Token의 재발급을 거부한다") {
                    // arrange
                    createUser("logout@example.com")
                    val cookie = checkNotNull(login("logout@example.com").getCookie("refreshToken"))

                    // act
                    val response = callResponse("POST", "/auth/logout", cookies = listOf(cookie))
                    val body = json.readTree(response.contentAsString)
                    val refresh = callResponse("POST", "/auth/refresh", cookies = listOf(cookie))

                    // assert
                    response.status shouldBe 200
                    body shouldBe parsed("""{"code":200,"message":"SUCCESS","timestamp":"${body["timestamp"].asString()}","data":{"ok":true}}""")
                    redis.hasKey(key(cookie.value)) shouldBe false
                    checkNotNull(response.getCookie("refreshToken")).maxAge shouldBe 0
                    refresh.status shouldBe 401
                }
            }

            `when`("기존 쿠키를 가진 채 다시 로그인하면") {
                then("이전 Refresh Token을 취소하고 새 쿠키로 재발급할 수 있다") {
                    // arrange
                    createUser("relogin@example.com")
                    val previous = checkNotNull(login("relogin@example.com").getCookie("refreshToken"))

                    // act
                    val response = login("relogin@example.com", previous)
                    val current = checkNotNull(response.getCookie("refreshToken"))
                    val oldRefresh = callResponse("POST", "/auth/refresh", cookies = listOf(previous))
                    val currentRefresh = callResponse("POST", "/auth/refresh", cookies = listOf(current))

                    // assert
                    response.status shouldBe 200
                    redis.hasKey(key(previous.value)) shouldBe false
                    oldRefresh.status shouldBe 401
                    currentRefresh.status shouldBe 200
                }
            }
        }

        given("쿠키 인증 요청의 CSRF 방어") {
            for (path in listOf("/auth/login", "/auth/register", "/auth/refresh", "/auth/logout")) {
                `when`("$path 요청에 전용 헤더가 없으면") {
                    then("로그인 또는 토큰 처리 전에 403 ApiResponse를 반환한다") {
                        // act
                        val response = callResponse("POST", path, cookieHeader = false)
                        val body = json.readTree(response.contentAsString)

                        // assert
                        response.status shouldBe 403
                        body shouldBe parsed("""{"code":403,"message":"접근 권한이 없습니다.",
                            "timestamp":"${body["timestamp"].asString()}","data":null}""")
                    }
                }
            }
            `when`("허용하지 않은 Origin에서 전용 헤더를 보내면") {
                then("CORS 필터가 요청을 차단한다") {
                    // act
                    val response = callResponse("POST", "/auth/refresh", origin = "https://untrusted.example")

                    // assert
                    response.status shouldBe 403
                    response.contentAsString shouldBe "Invalid CORS request"
                    response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN) shouldBe null
                }
            }
        }

        given("인증 오류와 저장소 오류의 구분") {
            `when`("비밀번호 변경에 현재 비밀번호가 틀리면") {
                then("업무 오류의 401에 Bearer 재발급 신호를 넣지 않는다") {
                    // arrange
                    val user = createUser("business-error@example.com")

                    // act
                    val response = callResponse("POST", "/auth/change-password", user.token,
                        """{"currentPassword":"incorrect","newPassword":"replacement-password"}""")
                    val protectedResponse = callResponse("GET", "/tasks?date=2026-11-03", "invalid")

                    // assert
                    response.status shouldBe 401
                    response.getHeader(HttpHeaders.WWW_AUTHENTICATE) shouldBe null
                    protectedResponse.status shouldBe 401
                    protectedResponse.getHeader(HttpHeaders.WWW_AUTHENTICATE) shouldBe "Bearer error=\"invalid_token\""
                }
            }
            `when`("Redis 명령이 저장소 오류로 실패하면") {
                then("503 ApiResponse를 반환하고 브라우저 쿠키를 지우지 않는다") {
                    // arrange
                    createUser("storage-error@example.com")
                    val cookie = checkNotNull(login("storage-error@example.com").getCookie("refreshToken"))
                    redis.delete(key(cookie.value))
                    redis.opsForHash<String, String>().put(key(cookie.value), "unexpected", "type")

                    // act
                    val response = callResponse("POST", "/auth/refresh", cookies = listOf(cookie))
                    val body = json.readTree(response.contentAsString)

                    // assert
                    response.status shouldBe 503
                    body shouldBe parsed("""{"code":503,"message":"인증 저장소에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.",
                        "timestamp":"${body["timestamp"].asString()}","data":null}""")
                    response.getHeader(HttpHeaders.SET_COOKIE) shouldBe null
                }
            }
        }
    }

    private fun login(email: String, previous: Cookie? = null): MockHttpServletResponse =
        callResponse("POST", "/auth/login", body =
            """{"email":"$email","password":"strong-fixture-password"}""",
            cookies = previous?.let { listOf(it) } ?: emptyList())

    private fun key(token: String): String = "refreshToken:" + HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(token.toByteArray(StandardCharsets.UTF_8)),
    )
}
