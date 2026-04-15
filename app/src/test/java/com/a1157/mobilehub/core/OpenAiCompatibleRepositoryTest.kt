package com.a1157.mobilehub.core

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalSerializationApi::class)
class OpenAiCompatibleRepositoryTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun retriesWithoutResponseFormatWhenGatewayRejectsIt() = runTest {
        val recordedBodies = mutableListOf<String>()
        val repository = createRepository { request, callIndex ->
            val body = requestBodyString(request)
            recordedBodies += body
            when (callIndex) {
                0 -> mockResponse(
                    code = 400,
                    body = """{"error":{"message":"response_format is not supported"}}""",
                )

                else -> mockResponse(
                    code = 200,
                    body = chatCompletionBody(
                        """
                        {
                          "focusScore": 91,
                          "todayConclusion": ["保留关键结论"],
                          "tomorrowPlan": ["继续按块执行"]
                        }
                        """.trimIndent(),
                    ),
                )
            }
        }

        val summary = repository.generateSummary(
            settings = testSettings(),
            context = DailyContext(dateKey = "2026-04-11"),
        )

        assertEquals(2, recordedBodies.size)
        assertTrue(recordedBodies.first().contains("response_format"))
        assertFalse(recordedBodies.last().contains("response_format"))
        assertEquals(91, summary.focusScore)
        assertEquals(listOf("保留关键结论"), summary.todayConclusion)
        assertEquals(listOf("继续按块执行"), summary.tomorrowPlan)
    }

    @Test
    fun parsesJsonFromMessageContentArray() = runTest {
        val repository = createRepository { _, _ ->
            mockResponse(
                code = 200,
                body = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": [
                          {
                            "type": "text",
                            "text": "{\"focusScore\":77,\"todayConclusion\":[\"先收敛结论\"],\"tomorrowPlan\":[\"明天先验证兼容层\"]}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent(),
            )
        }

        val summary = repository.generateSummary(
            settings = testSettings(),
            context = DailyContext(dateKey = "2026-04-11"),
        )

        assertEquals(77, summary.focusScore)
        assertEquals(listOf("先收敛结论"), summary.todayConclusion)
        assertEquals(listOf("明天先验证兼容层"), summary.tomorrowPlan)
    }

    private fun createRepository(
        handler: (request: Request, callIndex: Int) -> ResponseSpec,
    ): OpenAiCompatibleRepository {
        val counter = AtomicInteger(0)
        val httpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val spec = handler(chain.request(), counter.getAndIncrement())
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(spec.code)
                    .message("mock")
                    .body(spec.body.toResponseBody(spec.contentType.toMediaType()))
                    .apply {
                        spec.headers.forEach { (name, value) -> addHeader(name, value) }
                    }
                    .build()
            }
            .build()
        return OpenAiCompatibleRepository(JsonHttpClient(httpClient, json), json)
    }

    private fun testSettings(): AppSettings {
        return AppSettings(
            openAiBaseUrl = "https://example.com/v1",
            openAiApiKey = "sk-test",
            openAiModel = "test-model",
        )
    }

    private fun requestBodyString(request: Request): String {
        val buffer = Buffer()
        request.body?.writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun chatCompletionBody(content: String): String {
        return """
            {
              "choices": [
                {
                  "message": {
                    "content": ${json.encodeToString(content)}
                  }
                }
              ]
            }
        """.trimIndent()
    }

    private fun mockResponse(
        code: Int,
        body: String,
        contentType: String = "application/json",
        headers: Map<String, String> = emptyMap(),
    ): ResponseSpec {
        return ResponseSpec(
            code = code,
            body = body,
            contentType = contentType,
            headers = headers,
        )
    }

    private data class ResponseSpec(
        val code: Int,
        val body: String,
        val contentType: String,
        val headers: Map<String, String>,
    )
}
