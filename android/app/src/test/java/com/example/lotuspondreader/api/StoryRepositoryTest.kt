package com.example.lotuspondreader.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class StoryRepositoryTest {

    private fun createMockClient(handler: (Request) -> Response): HttpClient {
        return HttpClient(OkHttp) {
            engine {
                config {
                    addInterceptor { chain -> handler(chain.request()) }
                }
            }
            install(ContentNegotiation) {
                json(StoryRepository.defaultJsonConfig)
            }
        }
    }

    private fun jsonResponse(request: Request, body: String, code: Int = 200): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Error")
            .header("Content-Type", "application/json")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }

    private fun readRequestBody(request: Request): String {
        val body = request.body ?: return ""
        val buffer = Buffer()
        body.writeTo(buffer)
        return buffer.readUtf8()
    }

    @Test
    fun generateStory_success_parsesStoryAndMetadata() = runBlocking {
        var capturedUrl = ""
        var capturedBody = ""

        val mockClient = createMockClient { request ->
            capturedUrl = request.url.toString()
            capturedBody = readRequestBody(request)
            jsonResponse(
                request,
                """
                {
                  "modelVersion": "gemini-2.5-flash-lite",
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\"title\":\"蓮池潭散步\",\"sentences\":[{\"mandarin\":\"我們去蓮池潭散步。\",\"words\":[\"我們\",\"去\",\"蓮池潭\",\"散步\",\"。\"]}]}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        val result = repo.generateStory(
            apiKey = "secret-key-123",
            model = "gemini-flash-lite-latest",
            plot = "Walking by Lotus Pond at sunset",
            skillLevel = "A2 (Foundation)",
            length = 400,
            requiredTerms = "蓮池潭, 散步"
        )

        assertTrue(capturedUrl.contains("gemini-flash-lite-latest:generateContent"))
        assertTrue(capturedUrl.contains("key=secret-key-123"))
        assertTrue(capturedBody.contains("Walking by Lotus Pond at sunset"))
        assertTrue(capturedBody.contains("A2 (Foundation)"))
        assertTrue(capturedBody.contains("蓮池潭, 散步"))

        assertEquals("蓮池潭散步", result.title)
        assertEquals(1, result.sentences.size)
        assertEquals("我們去蓮池潭散步。", result.sentences[0].mandarin)
        assertEquals(listOf("我們", "去", "蓮池潭", "散步", "。"), result.sentences[0].words)
        assertEquals("蓮池潭, 散步", result.requiredTerms)
        assertEquals("gemini-2.5-flash-lite", result.modelUsed)
    }

    @Test
    fun generateStory_usesExtendedClientForFlashLatest() = runBlocking {
        var standardCalled = false
        var extendedCalled = false

        val standardClient = createMockClient { request ->
            standardCalled = true
            jsonResponse(request, """{"error":{"message":"Should not use standard client"}}""")
        }

        val extendedClient = createMockClient { request ->
            extendedCalled = true
            jsonResponse(
                request,
                """
                {
                  "modelVersion": "gemini-2.5-flash",
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\"title\":\"台北的雨\",\"sentences\":[{\"mandarin\":\"下雨了。\",\"words\":[\"下雨\",\"了\",\"。\"]}]}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = standardClient, extendedClient = extendedClient)
        val result = repo.generateStory(
            apiKey = "test-key",
            model = "gemini-flash-latest",
            plot = "Rainy evening in Taipei",
            skillLevel = "B3 (Intermediate)",
            length = 600,
            requiredTerms = ""
        )

        assertFalse(standardCalled)
        assertTrue(extendedCalled)
        assertEquals("台北的雨", result.title)
        assertEquals("gemini-2.5-flash", result.modelUsed)
    }

    @Test
    fun generateStory_truncatedJson_recoversPartialStory() = runBlocking {
        val mockClient = createMockClient { request ->
            jsonResponse(
                request,
                """
                {
                  "modelVersion": "gemini-2.5-flash-lite",
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\"title\":\"夜市冒險\",\"sentences\":[{\"mandarin\":\"今天天氣很好。\"},{\"mandarin\":\"我去逛夜市。\"},{\"mandarin\":\"還沒"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        val result = repo.generateStory(
            apiKey = "test-key",
            model = "gemini-flash-lite-latest",
            plot = "Night market adventure",
            skillLevel = "A1 (Entry)",
            length = 400,
            requiredTerms = ""
        )

        assertEquals("夜市冒險 [Truncated]", result.title)
        assertEquals(2, result.sentences.size)
        assertEquals("今天天氣很好。", result.sentences[0].mandarin)
        assertEquals("我去逛夜市。", result.sentences[1].mandarin)
    }

    @Test
    fun generateStory_apiError_redactsApiKey() = runBlocking {
        val secretKey = "AIzaSySuperSecretKey999"
        val mockClient = createMockClient { request ->
            jsonResponse(
                request,
                """{"error":{"code":400,"message":"Invalid API key $secretKey"}}"""
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        try {
            repo.generateStory(
                apiKey = secretKey,
                model = "gemini-flash-lite-latest",
                plot = "A trip to Tainan",
                skillLevel = "A1 (Entry)",
                length = 200,
                requiredTerms = ""
            )
            fail("Expected exception for Gemini API error")
        } catch (e: Exception) {
            val msg = e.message ?: ""
            assertFalse("Error message leaked API key: $msg", msg.contains(secretKey))
            assertEquals("Invalid API key [REDACTED]", msg)
        }
    }

    @Test
    fun generateStory_unknownHostException_returnsFriendlyOfflineMessage() = runBlocking {
        val mockClient = createMockClient { _ ->
            throw UnknownHostException(
                "Unable to resolve host \"generativelanguage.googleapis.com\": No address associated with hostname"
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        try {
            repo.generateStory(
                apiKey = "test-key",
                model = "gemini-flash-lite-latest",
                plot = "A morning walk in Hualien",
                skillLevel = "A1 (Entry)",
                length = 200,
                requiredTerms = ""
            )
            fail("Expected exception for UnknownHostException")
        } catch (e: Exception) {
            assertEquals(
                "No internet connection. Please check your Wi-Fi or network settings and try again.",
                e.message
            )
        }
    }

    @Test
    fun generateStory_timeoutException_returnsFriendlyTimeoutMessage() = runBlocking {
        val mockClient = createMockClient { _ ->
            throw SocketTimeoutException("Read timed out")
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        try {
            repo.generateStory(
                apiKey = "test-key",
                model = "gemini-flash-lite-latest",
                plot = "A train ride along the east coast",
                skillLevel = "A2 (Foundation)",
                length = 400,
                requiredTerms = ""
            )
            fail("Expected exception for SocketTimeoutException")
        } catch (e: Exception) {
            assertEquals(
                "The request timed out. Please check your connection and try again.",
                e.message
            )
        }
    }

    @Test
    fun generateStory_requestConfig_setsResponseSchemaAndOmitsLowTokenCap() = runBlocking {
        var capturedBody = ""

        val mockClient = createMockClient { request ->
            capturedBody = readRequestBody(request)
            jsonResponse(
                request,
                """
                {
                  "modelVersion": "gemini-2.5-flash-lite",
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\"title\":\"測試\",\"sentences\":[{\"mandarin\":\"你好。\",\"words\":[\"你好\",\"。\"]}]}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        repo.generateStory(
            apiKey = "test-key",
            model = "gemini-flash-lite-latest",
            plot = "Greeting in Kaohsiung",
            skillLevel = "Novice 1",
            length = 1000,
            requiredTerms = ""
        )

        assertTrue("Expected responseSchema in request body", capturedBody.contains("\"responseSchema\""))
        assertTrue(capturedBody.contains("\"title\""))
        assertTrue(capturedBody.contains("\"sentences\""))
        assertTrue(capturedBody.contains("\"mandarin\""))
        assertTrue(capturedBody.contains("\"words\""))
        assertFalse("Should not hardcode low maxOutputTokens cap", capturedBody.contains("\"maxOutputTokens\""))
    }

    @Test
    fun generateStory_truncatedJsonWithWordsArray_recoversSentencesAndWords() = runBlocking {
        val mockClient = createMockClient { request ->
            jsonResponse(
                request,
                """
                {
                  "modelVersion": "gemini-2.5-flash-lite",
                  "candidates": [
                    {
                      "finishReason": "MAX_TOKENS",
                      "content": {
                        "parts": [
                          {
                            "text": "{\"title\":\"臺南漫遊\",\"sentences\":[{\"mandarin\":\"今天陽光很好。\",\"words\":[\"今天\",\"陽光\",\"很好\",\"。\"]},{\"mandarin\":\"我說：\\\"真舒服。\\\"\",\"words\":[\"我\",\"說\",\"：\",\"真\",\"舒服\",\"。\"]},{\"mandarin\":\"還沒"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        val result = repo.generateStory(
            apiKey = "test-key",
            model = "gemini-flash-lite-latest",
            plot = "Sunny walk in Tainan",
            skillLevel = "A2 (Foundation)",
            length = 1000,
            requiredTerms = ""
        )

        assertEquals("臺南漫遊 [Truncated]", result.title)
        assertEquals(2, result.sentences.size)
        assertEquals("今天陽光很好。", result.sentences[0].mandarin)
        assertEquals(listOf("今天", "陽光", "很好", "。"), result.sentences[0].words)
        assertEquals("我說：\"真舒服。\"", result.sentences[1].mandarin)
        assertEquals(listOf("我", "說", "：", "真", "舒服", "。"), result.sentences[1].words)
    }

    @Test
    fun generateStory_maxTokensWithEmptyContent_surfacesFinishReason() = runBlocking {
        val mockClient = createMockClient { request ->
            jsonResponse(
                request,
                """
                {
                  "modelVersion": "gemini-2.5-flash",
                  "candidates": [
                    {
                      "finishReason": "MAX_TOKENS",
                      "content": {
                        "parts": []
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        try {
            repo.generateStory(
                apiKey = "test-key",
                model = "gemini-flash-latest",
                plot = "Long novella",
                skillLevel = "B4 (Upper Intermediate)",
                length = 1000,
                requiredTerms = ""
            )
            fail("Expected exception for MAX_TOKENS with empty content")
        } catch (e: Exception) {
            val msg = e.message ?: ""
            assertTrue("Expected MAX_TOKENS in message, got: $msg", msg.contains("MAX_TOKENS"))
        }
    }

    @Test
    fun fetchDynamicContent_setsResponseSchemaAndParsesResult() = runBlocking {
        var capturedBody = ""

        val mockClient = createMockClient { request ->
            capturedBody = readRequestBody(request)
            jsonResponse(
                request,
                """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\"result\":[\"Nǐ hǎo.\",\"Xièxie.\"]}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        val result = repo.fetchDynamicContent(
            apiKey = "test-key",
            model = "gemini-flash-lite-latest",
            type = "pinyin",
            sentences = listOf("你好。", "謝謝。")
        )

        assertTrue("Expected responseSchema in request body", capturedBody.contains("\"responseSchema\""))
        assertTrue(capturedBody.contains("\"result\""))
        assertFalse("Should not hardcode low maxOutputTokens cap", capturedBody.contains("\"maxOutputTokens\""))
        assertEquals(listOf("Nǐ hǎo.", "Xièxie."), result)
    }

    @Test
    fun generateGenrePrompt_setsPremiseSchemaAndReturnsCleanText() = runBlocking {
        var capturedBody = ""

        val mockClient = createMockClient { request ->
            capturedBody = readRequestBody(request)
            jsonResponse(
                request,
                """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\"premise\":\"A traveler visits his grandmother's tea farm in Maokong.\"}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        val result = repo.generateGenrePrompt(
            apiKey = "test-key",
            genre = "Daily Life"
        )

        assertTrue("Expected responseSchema in request body", capturedBody.contains("\"responseSchema\""))
        assertTrue("Expected premise property in schema", capturedBody.contains("\"premise\""))
        assertFalse("Should not use dynamic content result schema", capturedBody.contains("\"result\""))
        assertEquals("A traveler visits his grandmother's tea farm in Maokong.", result)
    }

    @Test
    fun generateGenrePrompt_arrayPayloadFallback_extractsCleanText() = runBlocking {
        val mockClient = createMockClient { request ->
            jsonResponse(
                request,
                """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\"result\":[\"A worried traveler visits Maokong.\"]}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val repo = StoryRepository(standardClient = mockClient, extendedClient = mockClient)
        val result = repo.generateGenrePrompt(
            apiKey = "test-key",
            genre = "Daily Life"
        )

        assertEquals("A worried traveler visits Maokong.", result)
        assertFalse(result.contains("{"))
        assertFalse(result.contains("}"))
        assertFalse(result.contains("["))
        assertFalse(result.contains("]"))
        assertFalse(result.contains("result:"))
    }
}
