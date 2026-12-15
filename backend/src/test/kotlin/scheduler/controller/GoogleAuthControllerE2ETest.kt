package scheduler.controller

import com.nimbusds.jose.JWSObject
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.Cookie
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import scheduler.E2ETest
import scheduler.model.dto.GoogleIdentityDto
import scheduler.support.GoogleOAuthSession

class GoogleAuthControllerE2ETest : E2ETest() {
    init {
        given("아직 가입하지 않은 Google 사용자") {
            `when`("Google 인증 후 가입 동의를 거절하거나 완료하면") {
                then("동의 전에는 저장하지 않고 동의 후 검증된 Google 정보로만 가입한다") {
                    // arrange
                    val session = googleIdentity("trusted-sub-001", "google-new@example.com")

                    // act
                    val result = googlePost("result", session)
                    val rejected = googlePost("signup", session, """{"name":"New member","agreeGoogleLink":false}""")
                    val countBefore = jdbc.queryForObject("select count(*) from users", Int::class.java)
                    val response = googlePost("signup", session,
                        """{"name":"New member","agreeGoogleLink":true,"email":"attacker@example.com","providerUserId":"forged-sub","role":"ADMIN","tier":"PRO"}""")
                    val body = json.readTree(response.contentAsString)
                    val id = body["data"]["user"]["id"].intValue()
                    val access = body["data"]["accessToken"].asString()
                    val cookie = checkNotNull(response.getCookie("refreshToken"))
                    val connection = callResponse("GET", "/auth/google/connection", access)
                    val nativeLogin = callResponse("POST", "/auth/login", body =
                        """{"email":"google-new@example.com","password":"any-password"}""")

                    // assert
                    assertData(result, 200, """{"status":"SIGNUP_REQUIRED","email":"google-new@example.com","name":"Google name"}""")
                    assertError(rejected, 400, "Google 계정 연결에 동의해주세요.")
                    countBefore shouldBe 0
                    assertData(response, 201,
                        """{"accessToken":"$access","user":{"id":$id,"email":"google-new@example.com","username":"New member"}}""")
                    jdbc.queryForMap("select email, password, name, role, tier from users where id=?", id) shouldBe
                        mapOf("email" to "google-new@example.com", "password" to null, "name" to "New member", "role" to "USER", "tier" to "FREE")
                    jdbc.queryForMap("select userId, provider, providerUserId from user_social_accounts") shouldBe
                        mapOf("userId" to id, "provider" to "GOOGLE", "providerUserId" to "trusted-sub-001")
                    cookie.path shouldBe "/api/auth"
                    cookie.isHttpOnly shouldBe true
                    cookie.secure shouldBe true
                    redis.keys("refreshToken:*").size shouldBe 1
                    response.getHeader(HttpHeaders.CACHE_CONTROL) shouldBe "no-store"
                    session.isInvalid shouldBe true
                    assertData(connection, 200, """{"enabled":true,"connected":true,"hasPassword":false}""")
                    assertError(nativeLogin, 401, "이메일 또는 비밀번호가 틀렸습니다.")
                }
            }
        }

        given("Google 연결이 없는 동일 이메일의 기존 회원") {
            `when`("Google 인증만으로 로그인하거나 가입하려고 하면") {
                then("기존 계정 인증을 요구하고 기존 회원에 자동 연결하지 않는다") {
                    // arrange
                    createUser("existing@example.com")
                    val session = googleIdentity("unlinked-sub", "existing@example.com")

                    // act
                    val result = googlePost("result", session)
                    val login = googlePost("login", session)
                    val signup = googlePost("signup", session, """{"name":"Duplicate","agreeGoogleLink":true}""")

                    // assert
                    assertData(result, 200, """{"status":"LINK_REQUIRED","email":"existing@example.com","name":"Google name"}""")
                    for (response in listOf(login, signup)) {
                        assertError(response, 409, "기존 계정으로 로그인한 뒤 Google 계정을 연결해주세요.")
                    }
                    jdbc.queryForObject("select count(*) from users", Int::class.java) shouldBe 1
                    jdbc.queryForObject("select count(*) from user_social_accounts", Int::class.java) shouldBe 0
                }
            }
        }

        given("기존 계정에 Google을 연결하는 절차") {
            `when`("비밀번호 재확인과 Google 인증을 거쳐 동의하면") {
                then("다른 사용자와 동의 없는 요청을 거부하고 인증한 계정에만 연결한다") {
                    // arrange
                    val owner = createUser("link-owner@example.com")
                    val other = createUser("link-other@example.com")
                    val wrongPassword = callResponse("POST", "/auth/google/link/start", owner.token,
                        """{"currentPassword":"wrong-password"}""")
                    val start = mvc.perform(post("/api/auth/google/link/start")
                        .header("Authorization", "Bearer ${owner.token}")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .contentType("application/json").content("""{"currentPassword":"strong-fixture-password"}"""))
                        .andReturn()
                    val session = start.request.getSession(false) as MockHttpSession
                    finishGoogle(session, "different-email@example.com", "link-owner-sub", linking = true)

                    // act
                    val otherAccount = googlePost("link", session, """{"agreeGoogleLink":true}""", other.token)
                    val withoutConsent = googlePost("link", session, """{"agreeGoogleLink":false}""", owner.token)
                    val response = googlePost("link", session, """{"agreeGoogleLink":true}""", owner.token)

                    // assert
                    assertError(wrongPassword, 401, "현재 비밀번호가 올바르지 않습니다.")
                    wrongPassword.getHeader(HttpHeaders.WWW_AUTHENTICATE) shouldBe null
                    assertData(start.response, 200, """{"authorizationPath":"/oauth2/authorization/google?intent=link"}""")
                    assertError(otherAccount, 401, "Google 인증 절차가 만료되었거나 유효하지 않습니다. 다시 시작해주세요.")
                    assertError(withoutConsent, 400, "Google 계정 연결에 동의해주세요.")
                    assertData(response, 200, """{"ok":true}""")
                    jdbc.queryForMap("select userId, provider, providerUserId from user_social_accounts") shouldBe
                        mapOf("userId" to owner.id, "provider" to "GOOGLE", "providerUserId" to "link-owner-sub")
                    session.isInvalid shouldBe true
                }
            }

            `when`("일반 Google 로그인 절차를 연결 확정에 사용하면") {
                then("기존 계정의 JWT가 있어도 연결 목적에 묶인 절차가 아니면 거부한다") {
                    // arrange
                    val owner = createUser("purpose-owner@example.com")
                    val session = googleIdentity("login-only-sub", "purpose-owner@example.com")

                    // act
                    val response = googlePost("link", session, """{"agreeGoogleLink":true}""", owner.token)

                    // assert
                    assertError(response, 401, "Google 인증 절차가 만료되었거나 유효하지 않습니다. 다시 시작해주세요.")
                    jdbc.queryForObject("select count(*) from user_social_accounts", Int::class.java) shouldBe 0
                }
            }
        }

        given("이미 다른 회원에게 연결된 Google 계정") {
            `when`("새로운 회원에게 동일한 Google 계정을 연결하면") {
                then("기존 연결을 유지하고 409를 반환한다") {
                    // arrange
                    val first = googlePost("signup", googleIdentity("reserved-sub", "first@example.com"),
                        """{"name":"First owner","agreeGoogleLink":true}""")
                    val firstId = json.readTree(first.contentAsString)["data"]["user"]["id"].intValue()
                    val other = createUser("second@example.com")
                    val session = linkIdentity(other.id, "reserved-sub", "first@example.com")

                    // act
                    val response = googlePost("link", session, """{"agreeGoogleLink":true}""", other.token)

                    // assert
                    assertError(response, 409, "이미 연결되었거나 사용할 수 없는 소셜 계정입니다.")
                    jdbc.queryForObject("select userId from user_social_accounts where providerUserId='reserved-sub'", Int::class.java) shouldBe firstId
                }
            }
        }

        given("Google 이메일이 변경된 연결 사용자") {
            `when`("변경된 Google 이메일이 다른 회원과 같아도 동일 sub로 로그인하면") {
                then("이메일 대신 연결 기록의 사용자를 식별하고 현재 Refresh Token을 교체한다") {
                    // arrange
                    val signup = googlePost("signup", googleIdentity("stable-sub", "original@example.com"),
                        """{"name":"Stable owner","agreeGoogleLink":true}""")
                    val ownerId = json.readTree(signup.contentAsString)["data"]["user"]["id"].intValue()
                    val currentCookie = checkNotNull(signup.getCookie("refreshToken"))
                    createUser("changed@example.com")
                    val session = googleIdentity("stable-sub", "changed@example.com")

                    // act
                    val response = googlePost("login", session, cookies = listOf(currentCookie))
                    val body = json.readTree(response.contentAsString)
                    val access = body["data"]["accessToken"].asString()
                    val claims = JWSObject.parse(access).payload.toJSONObject()
                    val oldRefresh = callResponse("POST", "/auth/refresh", cookies = listOf(currentCookie))

                    // assert
                    assertData(response, 200,
                        """{"accessToken":"$access","user":{"id":$ownerId,"email":"original@example.com","username":"Stable owner"}}""")
                    claims["sub"].toString() shouldBe ownerId.toString()
                    claims["email"] shouldBe "original@example.com"
                    oldRefresh.status shouldBe 401
                    session.isInvalid shouldBe true
                }
            }
        }

        given("삭제된 사용자 또는 소셜 연결") {
            for (deleted in listOf("users", "user_social_accounts")) {
                `when`("$deleted 행이 삭제 상태인 Google 계정으로 로그인하면") {
                    then("활성 사용자만 로그인하도록 401을 반환한다") {
                        // arrange
                        googlePost("signup", googleIdentity("inactive-sub", "inactive@example.com"),
                            """{"name":"Inactive","agreeGoogleLink":true}""")
                        jdbc.update("update $deleted set deletedAt=current_timestamp")
                        val session = googleIdentity("inactive-sub", "inactive@example.com")

                        // act
                        val response = googlePost("login", session)

                        // assert
                        assertError(response, 401, "Google 인증 절차가 만료되었거나 유효하지 않습니다. 다시 시작해주세요.")
                        response.getCookie("refreshToken") shouldBe null
                    }
                }
            }
        }

        given("Google OAuth 필터와 JWT API 체인의 분리") {
            `when`("Google 인증 요청의 state를 바꿔 콜백을 보내면") {
                then("Google 토큰 교환 전에 실패하고 HTTP 세션만으로 보호 API에 접근할 수 없다") {
                    // arrange
                    val start = mvc.perform(get("/oauth2/authorization/google")).andReturn()
                    val session = start.request.getSession(false) as MockHttpSession

                    // act
                    val protectedApi = mvc.perform(get("/api/tasks?date=2026-12-02").session(session)).andReturn().response
                    val callback = mvc.perform(get("/login/oauth2/code/google").session(session)
                        .param("code", "must-not-be-exchanged").param("state", "forged-state")).andReturn().response

                    // assert
                    start.response.status shouldBe 302
                    start.response.redirectedUrl!!.startsWith("https://accounts.google.com/") shouldBe true
                    protectedApi.status shouldBe 401
                    protectedApi.getHeader(HttpHeaders.WWW_AUTHENTICATE) shouldBe "Bearer"
                    callback.status shouldBe 302
                    callback.redirectedUrl shouldBe "http://localhost:5003/oauth2/failure"
                    session.isInvalid shouldBe true
                }
            }
        }

        given("쿠키 기반 Google 후속 요청") {
            for (path in listOf("result", "login", "signup", "cancel", "link/start", "link")) {
                `when`("$path 요청에 전용 헤더가 없으면") {
                    then("업무 처리 전에 403을 반환한다") {
                        // act
                        val response = callResponse("POST", "/auth/google/$path", cookieHeader = false)

                        // assert
                        assertError(response, 403, "접근 권한이 없습니다.")
                    }
                }
            }
            `when`("Google 인증 결과가 없거나 취소된 세션으로 요청하면") {
                then("401을 반환하고 Bearer 재발급을 유발하지 않는다") {
                    // arrange
                    val session = googleIdentity("cancel-sub", "cancel@example.com")

                    // act
                    val missing = callResponse("POST", "/auth/google/result")
                    val cancelled = googlePost("cancel", session)
                    val reused = callResponse("POST", "/auth/google/login")

                    // assert
                    assertData(cancelled, 200, """{"ok":true}""")
                    for (response in listOf(missing, reused)) {
                        assertError(response, 401, "Google 인증 절차가 만료되었거나 유효하지 않습니다. 다시 시작해주세요.")
                        response.getHeader(HttpHeaders.WWW_AUTHENTICATE) shouldBe null
                    }
                    session.isInvalid shouldBe true
                }
            }
        }
    }

    // Fixture at the trusted Google-authentication boundary. The Google network/token-validation path is not simulated here.
    private fun googleIdentity(subject: String, email: String): MockHttpSession =
        finishGoogle(MockHttpSession(), email, subject, linking = false)

    private fun linkIdentity(userId: Int, subject: String, email: String): MockHttpSession {
        val request = MockHttpServletRequest()
        applicationContext.getBean(GoogleOAuthSession::class.java).prepareLink(request, userId)
        return finishGoogle(request.getSession(false) as MockHttpSession, email, subject, linking = true)
    }

    private fun finishGoogle(session: MockHttpSession, email: String, subject: String, linking: Boolean): MockHttpSession {
        val request = MockHttpServletRequest().apply { setSession(session); setParameter("state", "fixture-state") }
        val flows = applicationContext.getBean(GoogleOAuthSession::class.java)
        flows.begin(request, "fixture-state", linking)
        // begin(LOGIN) replaces the supplied session to prevent fixation, so complete using the new one.
        flows.authenticated(request, GoogleIdentityDto(subject, email, "Google name"))
        return request.getSession(false) as MockHttpSession
    }

    private fun googlePost(path: String, session: MockHttpSession, body: String? = null, token: String? = null,
        cookies: List<Cookie> = emptyList()): MockHttpServletResponse {
        val request = post("/api/auth/google/$path").servletPath("/api/auth/google/$path").session(session)
            .header("X-Requested-With", "XMLHttpRequest")
        body?.let { request.contentType("application/json").content(it) }
        token?.let { request.header("Authorization", "Bearer $it") }
        if (cookies.isNotEmpty()) request.cookie(*cookies.toTypedArray())
        return mvc.perform(request).andReturn().response
    }

    private fun assertData(response: MockHttpServletResponse, status: Int, data: String) {
        val body = json.readTree(response.contentAsString)
        response.status shouldBe status
        body shouldBe parsed("""{"code":$status,"message":"SUCCESS","timestamp":"${body["timestamp"].asString()}","data":$data}""")
    }

    private fun assertError(response: MockHttpServletResponse, status: Int, message: String) {
        val body = json.readTree(response.contentAsString)
        response.status shouldBe status
        body shouldBe parsed("""{"code":$status,"message":"$message","timestamp":"${body["timestamp"].asString()}","data":null}""")
    }
}
