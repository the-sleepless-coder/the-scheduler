package scheduler.support

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import scheduler.UnitTest
import scheduler.config.AuthProperties
import scheduler.config.GoogleOAuthProperties
import scheduler.exception.InvalidGoogleFlow
import scheduler.model.dto.GoogleIdentityDto

class GoogleOAuthSessionTest : UnitTest({
    given("Google 임시 인증의 만료와 일회 사용") {
        `when`("인증 완료가 최초 요청에서 정확히 5분 지난 시점이면") {
            then("세션이 살아 있어도 결과를 거절한다") {
                // arrange
                val clock = GoogleTestClock()
                val flow = flows(clock)
                val request = MockHttpServletRequest().apply { setParameter("state", "original-state") }
                flow.begin(request, "original-state", linking = false)
                flow.authenticated(request, identity())
                clock.time = clock.time.plusSeconds(300)

                // act & assert
                shouldThrow<InvalidGoogleFlow> { flow.pending(request) }
            }
        }
        `when`("같은 임시 인증으로 완료 요청을 두 번 보내면") {
            then("첫 요청만 처리하고 두 번째 요청에서는 작업을 실행하지 않는다") {
                // arrange
                val flow = flows(GoogleTestClock())
                val request = MockHttpServletRequest().apply { setParameter("state", "original-state") }
                val response = MockHttpServletResponse()
                flow.begin(request, "original-state", linking = false)
                flow.authenticated(request, identity())
                var executions = 0

                // act
                flow.complete(request, response, GoogleFlowPurpose.LOGIN) { executions++ }
                val error = shouldThrow<InvalidGoogleFlow> {
                    flow.complete(request, response, GoogleFlowPurpose.LOGIN) { executions++ }
                }

                // assert
                executions shouldBe 1
                error.message shouldBe "Google 인증 절차가 만료되었거나 유효하지 않습니다. 다시 시작해주세요."
                response.getCookie(GoogleOAuthSession.COOKIE_NAME)!!.maxAge shouldBe 0
            }
        }
    }
    given("기존 계정에 묶은 Google 연결 인증") {
        `when`("저장한 state와 다른 인증 응답을 전달하면") {
            then("Google 인증 결과를 저장하지 않는다") {
                // arrange
                val flow = flows(GoogleTestClock())
                val request = MockHttpServletRequest().apply { setParameter("state", "wrong-state") }
                flow.prepareLink(request, 42)
                flow.begin(request, "bound-state", linking = true)

                // act & assert
                shouldThrow<InvalidGoogleFlow> { flow.authenticated(request, identity()) }
                shouldThrow<InvalidGoogleFlow> { flow.pending(request) }
            }
        }
        `when`("사전에 기존 계정을 인증하지 않고 연결 목적으로 시작하면") {
            then("연결 절차 생성을 거부한다") {
                // arrange
                val flow = flows(GoogleTestClock())

                // act & assert
                shouldThrow<InvalidGoogleFlow> { flow.begin(MockHttpServletRequest(), "unbound-state", linking = true) }
            }
        }
    }
})

private fun flows(clock: Clock) = GoogleOAuthSession(
    GoogleOAuthProperties(Duration.ofMinutes(5), enabled = true, clientId = "test-client", clientSecret = "test-secret"),
    AuthProperties(Duration.ofMinutes(15), Duration.ofDays(14)),
    clock,
)

private fun identity() = GoogleIdentityDto("fixed-google-sub", "owner@example.com", "Owner")

private class GoogleTestClock(var time: Instant = Instant.parse("2026-12-02T00:00:00Z")) : Clock() {
    override fun instant(): Instant = time
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = Clock.fixed(time, zone)
}
