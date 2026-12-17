package com.bandpilot.app

import com.bandpilot.app.data.remote.BffApiClient
import com.bandpilot.app.data.remote.BffApiException
import com.bandpilot.app.data.remote.ExamModule
import com.bandpilot.app.data.remote.GradeSessionRequestDto
import com.bandpilot.app.data.remote.NextAuthStepDto
import com.bandpilot.app.data.remote.toDomain
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradingApiClientTest {

    @Test
    fun gradeSession_sendsBearerAndAppHeadersAndNormalizesScores() = runTest {
        var capturedAppHeader: String? = null
        var capturedAuthHeader: String? = null
        val engine = MockEngine { request ->
            capturedAppHeader = request.headers["X-BandPilot-App"]
            capturedAuthHeader = request.headers[HttpHeaders.Authorization]
            respond(
                content = """
                    {
                      "attempt": {
                        "id": 42,
                        "authUid": "usr_test123",
                        "module": "WRITING_TASK_1",
                        "promptId": "wt1_01",
                        "promptTitle": "Urban Commute Modes",
                        "responseText": "Cars declined significantly while rail grew steadily.",
                        "wordCount": 155,
                        "durationSeconds": 900,
                        "createdAtEpochMs": 1700000000000,
                        "grade": {
                          "overall_band": 6.62,
                          "criteria": {
                            "task_response": { "score": 6.5, "feedback": "Clear overview." },
                            "coherence_cohesion": { "score": 6.4, "feedback": "Logical paragraphing." },
                            "lexical_resource": { "score": 6.0, "feedback": "Good range with minor repetition." },
                            "grammar_accuracy": { "score": 6.5, "feedback": "Accurate complex clauses." }
                          },
                          "top_3_weaknesses": ["Repetitive linkers", "Limited hedging", "Minor article slips"],
                          "sentence_upgrades": [
                            {
                              "original": "Cars got less in 2025.",
                              "upgraded_band_8": "Private vehicle usage declined substantially by 2025.",
                              "reason": "Replaces informal phrasing with precise academic collocation."
                            }
                          ],
                          "examiner_summary": "Add a sharper concluding synthesis."
                        }
                      },
                      "gradingSource": "gemini",
                      "bootstrap": {
                        "user": { "authUid": "usr_test123", "displayName": "Alex" },
                        "settings": { "targetBand": 7.5, "isDarkTheme": true, "soundEffectsEnabled": true },
                        "entitlement": { "paywallEnabled": false, "allSessionsUnlocked": true },
                        "dashboard": { "totalMocksCompleted": 1 },
                        "attempts": [],
                        "mistakes": []
                      }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val client = BffApiClient(
            baseUrl = "https://bff.example.com",
            engine = engine,
            tokenProvider = { "jwt_mfa_token" },
            appVersionHeader = "bandpilot-android/1.0.0"
        )

        val response = client.gradeSession(
            GradeSessionRequestDto(
                module = ExamModule.WRITING_TASK_1,
                promptId = "wt1_01",
                responseText = "Cars declined significantly while rail grew steadily.",
                durationSeconds = 900
            )
        )

        assertEquals("bandpilot-android/1.0.0", capturedAppHeader)
        assertEquals("Bearer jwt_mfa_token", capturedAuthHeader)
        assertEquals(42L, response.attempt.id)
        val domainAttempt = response.attempt.toDomain()
        assertEquals(6.5, domainAttempt.grade.overallBand, 0.001)
        assertEquals(6.5, domainAttempt.grade.criteria.coherenceCohesion.score, 0.001)
    }

    @Test
    fun protectedRoutes_map401And403MfaRequiredAnd429Cleanly() = runTest {
        val engine401 = MockEngine {
            respond(
                content = """{"error":"Authentication required.","errorCode":"UNAUTHENTICATED"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val client401 = BffApiClient("https://bff.example.com", engine401, tokenProvider = { null })
        val err401 = runCatching { client401.fetchBootstrap() }.exceptionOrNull()
        assertTrue(err401 is BffApiException.Unauthenticated)

        val engine403 = MockEngine {
            respond(
                content = """{"error":"MFA required","errorCode":"MFA_REQUIRED","nextStep":"VERIFY_PHONE_OTP"}""",
                status = HttpStatusCode.Forbidden,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val client403 = BffApiClient("https://bff.example.com", engine403, tokenProvider = { "pre_mfa" })
        val err403 = runCatching { client403.fetchBootstrap() }.exceptionOrNull()
        assertTrue(err403 is BffApiException.MfaRequired)
        assertEquals(NextAuthStepDto.VERIFY_PHONE_OTP, (err403 as BffApiException.MfaRequired).nextStep)

        val engine429 = MockEngine {
            respond(
                content = """{"error":"Rate limit exceeded."}""",
                status = HttpStatusCode.TooManyRequests,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val client429 = BffApiClient("https://bff.example.com", engine429, tokenProvider = { "tok" })
        val err429 = runCatching { client429.fetchBootstrap() }.exceptionOrNull()
        assertTrue(err429 is BffApiException.RateLimited)
    }
}
