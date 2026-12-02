package scheduler.controller

import io.kotest.matchers.shouldBe
import scheduler.E2ETest
import tools.jackson.databind.node.ObjectNode

class RequestValidationE2ETest : E2ETest() {
    init {
        given("a task request with a Unicode title") {
            `when`("the title contains 201 code points") {
                then("the DTO validation returns the complete 400 response") {
                    // arrange
                    val user = createUser("validation@example.com")
                    val title = "😀".repeat(201)

                    // act
                    val response = call("POST", "/tasks", 400, user.token,
                        """{"title":"$title","date":"2026-11-04"}""")

                    // assert
                    response shouldBe parsed("""{"code":400,
                        "message":"title must be shorter than or equal to 200 characters",
                        "timestamp":"${response["timestamp"].asString()}","data":null}""")
                }
            }
        }

        given("JSON values that do not match the request DTO types") {
            val cases = listOf(
                "numeric title" to """{"title":0,"date":"2026-11-04"}""",
                "invalid date" to """{"title":"Task","date":"2026-02-30"}""",
            )
            for ((name, body) in cases) {
                `when`("a task is created with $name") {
                    then("the binding error returns 400 without saving a task") {
                        // arrange
                        val user = createUser("types@example.com")

                        // act
                        val response = call("POST", "/tasks", 400, user.token, body)

                        // assert
                        response shouldBe parsed("""{"code":400,"message":"Bad Request",
                            "timestamp":"${response["timestamp"].asString()}","data":null}""")
                        jdbc.queryForObject("select count(*) from tasks", Int::class.java) shouldBe 0
                    }
                }
            }
        }

        given("a task with a category and a time") {
            `when`("PATCH omits the fields, sends null, or tries to send the server's presence flags") {
                then("only explicitly supplied task fields change") {
                    // arrange
                    val user = createUser("patch@example.com")
                    val task = call("POST", "/tasks", 201, user.token,
                        """{"title":"Before","date":"2026-11-04","category":"Personal","startTime":"09:30"}""")
                    val id = task["id"].intValue()

                    // act
                    val omitted = call("PATCH", "/tasks/$id", 200, user.token,
                        """{"title":"After","categoryProvided":true,"startTimeProvided":true}""")
                    val suppressed = call("PATCH", "/tasks/$id", 200, user.token,
                        """{"category":"Schedule","isChore":null}""")
                    val cleared = call("PATCH", "/tasks/$id", 200, user.token,
                        """{"category":null,"startTime":null}""")

                    // assert
                    val expectedOmitted = task.deepCopy() as ObjectNode
                    expectedOmitted.put("title", "After")
                    expectedOmitted.put("updatedAt", omitted["updatedAt"].asString())
                    omitted shouldBe expectedOmitted

                    val expectedSuppressed = expectedOmitted.deepCopy()
                    expectedSuppressed.put("category", "Schedule")
                    expectedSuppressed.put("updatedAt", suppressed["updatedAt"].asString())
                    suppressed shouldBe expectedSuppressed

                    val expectedCleared = expectedSuppressed.deepCopy()
                    expectedCleared.putNull("category")
                    expectedCleared.putNull("startTime")
                    expectedCleared.put("updatedAt", cleared["updatedAt"].asString())
                    cleared shouldBe expectedCleared
                }
            }
        }

        given("an existing task") {
            for ((name, patch) in listOf(
                "fractional order" to """{"top3Order":1.5}""",
                "string boolean" to """{"completed":"true"}""",
                "out-of-range order" to """{"top3Order":11}""",
            )) {
                `when`("a PATCH request contains $name") {
                    then("the request returns 400 and leaves the task unchanged") {
                        // arrange
                        val user = createUser("numeric@example.com")
                        val task = call("POST", "/tasks", 201, user.token,
                            """{"title":"Unchanged","date":"2026-11-04"}""")
                        val id = task["id"].intValue()

                        // act
                        val response = call("PATCH", "/tasks/$id", 400, user.token, patch)

                        // assert
                        response["code"].intValue() shouldBe 400
                        call("GET", "/tasks?date=2026-11-04", 200, user.token) shouldBe
                            parsed("[$task]")
                    }
                }
            }
        }

        given("a memo item with content") {
            `when`("PATCH omits content and later explicitly clears it") {
                then("omission keeps the content and null removes it") {
                    // arrange
                    val user = createUser("memo-patch@example.com")
                    val id = memo(user.token, "Before")
                    val stored = call("PATCH", "/memo-items/$id", 200, user.token,
                        """{"content":"Keep this"}""")

                    // act
                    val omitted = call("PATCH", "/memo-items/$id", 200, user.token,
                        """{"text":"After","contentProvided":true}""")
                    val cleared = call("PATCH", "/memo-items/$id", 200, user.token,
                        """{"content":null}""")

                    // assert
                    val expectedOmitted = stored.deepCopy() as ObjectNode
                    expectedOmitted.put("text", "After")
                    omitted shouldBe expectedOmitted
                    val expectedCleared = expectedOmitted.deepCopy()
                    expectedCleared.putNull("content")
                    cleared shouldBe expectedCleared
                }
            }
        }

        given("a mind topic with content") {
            `when`("PATCH omits content and later explicitly clears it") {
                then("the topic's other fields and omitted content remain intact") {
                    // arrange
                    val user = createUser("topic-patch@example.com")
                    val topic = call("POST", "/mind-topics", 201, user.token,
                        """{"month":"2026-11","name":"Before"}""")
                    val id = topic["id"].intValue()
                    val stored = call("PATCH", "/mind-topics/$id", 200, user.token,
                        """{"content":"Keep this","isFolder":true}""")

                    // act
                    val omitted = call("PATCH", "/mind-topics/$id", 200, user.token,
                        """{"name":"After","contentProvided":true}""")
                    val cleared = call("PATCH", "/mind-topics/$id", 200, user.token,
                        """{"content":null}""")

                    // assert
                    val expectedOmitted = stored.deepCopy() as ObjectNode
                    expectedOmitted.put("name", "After")
                    omitted shouldBe expectedOmitted
                    val expectedCleared = expectedOmitted.deepCopy()
                    expectedCleared.putNull("content")
                    cleared shouldBe expectedCleared
                }
            }
        }

        given("monthly memo requests") {
            `when`("blank content is sent for a new and an existing memo") {
                then("the existing blank-content save and delete behavior is preserved") {
                    // arrange
                    val user = createUser("blank-memo@example.com")
                    val saved = call("PUT", "/month-memos", 200, user.token,
                        """{"date":"2026-11-04","category":"Study","content":"Entry"}""")
                    val id = saved["id"].intValue()

                    // act
                    val empty = call("PUT", "/month-memos", 200, user.token,
                        """{"date":"2026-11-05","category":"Study","content":""}""")
                    val deleted = call("PUT", "/month-memos", 200, user.token,
                        """{"id":$id,"date":"2026-11-04","category":"Study","content":" "}""")

                    // assert
                    empty shouldBe parsed("""{"ok":true,"deleted":false}""")
                    deleted shouldBe parsed("""{"ok":true,"deleted":true}""")
                    call("GET", "/month-memos?month=2026-11", 200, user.token) shouldBe parsed("[]")
                }
            }
        }
    }
}
