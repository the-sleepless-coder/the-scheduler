package scheduler

import jakarta.servlet.http.Cookie
import io.kotest.core.spec.style.BehaviorSpec
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.http.HttpMethod
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.containers.GenericContainer
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

abstract class UnitTest(body: BehaviorSpec.() -> Unit) : BehaviorSpec(body)

abstract class IntegrationTest : BehaviorSpec() {
    private lateinit var mysql: MySQLContainer
    private lateinit var redisContainer: RedisTestContainer
    protected lateinit var applicationContext: ConfigurableApplicationContext
    protected lateinit var jdbc: JdbcTemplate
    protected lateinit var redis: StringRedisTemplate
    private val tables = listOf("user_social_accounts", "tasks", "recurring_items", "week_items", "period_items", "memo_items",
        "memo_item_logs", "month_memos", "mind_topics", "hidden_folders", "users")

    init {
        beforeSpec {
            mysql = MySQLContainer("mysql:8.0")
                .withDatabaseName("scheduler_test")
                .withUsername("scheduler_test")
                .withPassword("scheduler-test-password")
                .withInitScript("db/migration/V1__legacy_schema.sql")
            mysql.start()
            redisContainer = RedisTestContainer()
                .withExposedPorts(6379)
                .withCommand("redis-server", "--requirepass", TEST_REDIS_PASSWORD)
            redisContainer.start()
            applicationContext = SpringApplicationBuilder(SchedulerApplication::class.java).run(
                "--server.port=0",
                "--spring.datasource.url=${mysql.jdbcUrl}",
                "--spring.datasource.username=${mysql.username}",
                "--spring.datasource.password=${mysql.password}",
                "--spring.flyway.baseline-on-migrate=true",
                "--scheduler.jwt-secret=$TEST_SECRET",
                "--spring.data.redis.host=${redisContainer.host}",
                "--spring.data.redis.port=${redisContainer.getMappedPort(6379)}",
                "--spring.data.redis.password=$TEST_REDIS_PASSWORD",
                "--scheduler.auth.cookie-secure=true",
                "--scheduler.auth.access-token-ttl=15m",
                "--scheduler.auth.refresh-token-ttl=14d",
                "--scheduler.google.enabled=true",
                "--scheduler.google.client-id=test-google-client",
                "--scheduler.google.client-secret=test-google-secret",
            )
            jdbc = applicationContext.getBean(JdbcTemplate::class.java)
            redis = applicationContext.getBean(StringRedisTemplate::class.java)
        }
        beforeEach { cleanUp() }
        afterEach { cleanUp() }
        afterSpec {
            try {
                if (::applicationContext.isInitialized) applicationContext.close()
            } finally {
                try {
                    if (::redisContainer.isInitialized) redisContainer.stop()
                } finally {
                    if (::mysql.isInitialized) mysql.stop()
                }
            }
        }
    }

    private fun cleanUp() {
        if (::jdbc.isInitialized) tables.forEach { jdbc.update("delete from $it") }
        if (::redis.isInitialized) redis.connectionFactory!!.connection.use { it.serverCommands().flushDb() }
    }

    companion object {
        const val TEST_SECRET = "local-legacy-test-secret"
        const val TEST_REDIS_PASSWORD = "scheduler-test-redis-password"
    }
}

abstract class E2ETest : IntegrationTest() {
    protected lateinit var mvc: MockMvc
    protected lateinit var json: JsonMapper

    init {
        beforeSpec {
            mvc = MockMvcBuilders.webAppContextSetup(applicationContext as WebApplicationContext)
                .apply<DefaultMockMvcBuilder>(springSecurity())
                .build()
            json = applicationContext.getBean(JsonMapper::class.java)
        }
    }

    protected fun call(method: String, path: String, status: Int, token: String? = null,
        body: String? = null): JsonNode {
        val response = callResponse(method, path, token, body)
        val content = response.getContentAsString(Charsets.UTF_8)
        check(response.status == status) { "$method $path returned ${response.status}, expected $status" }
        return json.readTree(content)
    }

    protected fun callResponse(
        method: String, path: String, token: String? = null, body: String? = null,
        cookies: List<Cookie> = emptyList(), cookieHeader: Boolean = true, origin: String? = null,
    ): MockHttpServletResponse {
        val request = request(HttpMethod.valueOf(method), "/api$path")
            .servletPath("/api${path.substringBefore('?')}")
        token?.let { request.header("Authorization", "Bearer $it") }
        body?.let { request.contentType("application/json").content(it) }
        if (cookieHeader) request.header("X-Requested-With", "XMLHttpRequest")
        origin?.let { request.header("Origin", it) }
        if (cookies.isNotEmpty()) request.cookie(*cookies.toTypedArray())
        return mvc.perform(request).andReturn().response
    }

    protected fun createUser(email: String): TestUser {
        val response = call("POST", "/auth/register", 201,
            body = """{"email":"$email","name":"Test user","password":"strong-fixture-password"}""")
        return TestUser(response["data"]["user"]["id"].intValue(), response["data"]["accessToken"].asString())
    }

    protected fun memo(token: String, name: String, parent: Int? = null, category: String = "Study"): Int =
        call("POST", "/memo-items", 201, token,
            """{"month":"2026-11","category":"$category","text":"$name","parentId":$parent}""")["id"].intValue()

    protected fun parsed(body: String) = json.readTree(body)
}

data class TestUser(val id: Int, val token: String)

private class RedisTestContainer : GenericContainer<RedisTestContainer>("redis:8-alpine")
