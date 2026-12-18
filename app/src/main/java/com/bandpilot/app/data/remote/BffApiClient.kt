package com.bandpilot.app.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URLEncoder

sealed class BffApiException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Unauthenticated(message: String) : BffApiException(message)
    class MfaRequired(
        message: String,
        val nextStep: NextAuthStepDto
    ) : BffApiException(message)
    class RateLimited(message: String) : BffApiException(message)
    class Conflict(message: String, val errorCode: String? = null) : BffApiException(message)
    class NotFound(message: String, val errorCode: String? = null) : BffApiException(message)
    class NetworkUnavailable(message: String, cause: Throwable? = null) : BffApiException(message, cause)
    class ServerError(
        message: String,
        val errorCode: String? = null,
        val httpStatus: Int = 500
    ) : BffApiException(message)
}

interface BffGateway {
    fun googleOAuthStartUrl(redirectUri: String = "bandpilot://auth/callback"): String
    suspend fun getAuthConfig(): AuthConfigDto
    suspend fun register(name: String, email: String, password: String): AuthPayloadDto
    suspend fun loginEmail(email: String, password: String): AuthPayloadDto
    suspend fun loginGoogleIdToken(idToken: String): AuthPayloadDto
    suspend fun exchangeGoogleTicket(ticket: String): AuthPayloadDto
    suspend fun startPhoneLogin(phone: String): PhoneLoginStartResponseDto
    suspend fun verifyPhoneLogin(challengeId: String?, phone: String, code: String): AuthPayloadDto
    suspend fun fetchAuthMe(tokenOverride: String? = null): AuthPayloadDto
    suspend fun startGoogleLink(): GoogleLinkStartResponseDto
    suspend fun sendEmailVerificationCode(email: String? = null): OtpChallengeDto
    suspend fun verifyEmailCode(challengeId: String?, code: String): AuthPayloadDto
    suspend fun sendPhoneOtp(phone: String?): OtpChallengeDto
    suspend fun verifyPhoneOtp(challengeId: String?, phone: String?, code: String): AuthPayloadDto
    suspend fun logout()
    suspend fun fetchBootstrap(): BootstrapPayloadDto
    suspend fun fetchPrompts(): PromptsPayloadDto
    suspend fun fetchAttemptById(attemptId: Long): AttemptResponseDto
    suspend fun gradeSession(request: GradeSessionRequestDto): GradeSessionResponseDto
    suspend fun saveMistake(request: SaveMistakeRequestDto): SaveMistakeResponseDto
    suspend fun saveMistakesBulk(request: BulkMistakeRequestDto): BulkMistakeResponseDto
    suspend fun deleteMistake(id: Long): OkBootstrapResponseDto
    suspend fun acknowledgeAward(awardId: String): OkBootstrapResponseDto
    suspend fun updateSettings(request: UpdateSettingsRequestDto): BootstrapPayloadDto
    suspend fun updateProfile(request: UpdateProfileRequestDto): BootstrapPayloadDto
    suspend fun clearStudyData(): BootstrapPayloadDto
}

class BffApiClient(
    private val baseUrl: String,
    engine: HttpClientEngine,
    private val tokenProvider: () -> String?,
    private val appVersionHeader: String = "bandpilot-android/1.0.0"
) : BffGateway {

    private val cleanBase = baseUrl.trimEnd('/')

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val httpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 45_000
            socketTimeoutMillis = 45_000
        }
    }

    override fun googleOAuthStartUrl(redirectUri: String): String {
        val encoded = URLEncoder.encode(redirectUri, Charsets.UTF_8.name())
        return "$cleanBase/api/auth/google/start?redirect_uri=$encoded"
    }

    override suspend fun getAuthConfig(): AuthConfigDto = executeJson {
        httpClient.get("$cleanBase/api/auth/config") {
            header("X-BandPilot-App", appVersionHeader)
        }
    }

    override suspend fun register(name: String, email: String, password: String): AuthPayloadDto = executeJson {
        httpClient.post("$cleanBase/api/auth/register") {
            contentType(ContentType.Application.Json)
            header("X-BandPilot-App", appVersionHeader)
            setBody(RegisterRequestDto(name = name, email = email, password = password))
        }
    }

    override suspend fun loginEmail(email: String, password: String): AuthPayloadDto = executeJson {
        httpClient.post("$cleanBase/api/auth/login/email") {
            contentType(ContentType.Application.Json)
            header("X-BandPilot-App", appVersionHeader)
            setBody(EmailLoginRequestDto(email = email, password = password))
        }
    }

    override suspend fun loginGoogleIdToken(idToken: String): AuthPayloadDto = executeJson {
        httpClient.post("$cleanBase/api/auth/login/google") {
            contentType(ContentType.Application.Json)
            header("X-BandPilot-App", appVersionHeader)
            setBody(GoogleIdLoginRequestDto(idToken = idToken))
        }
    }

    override suspend fun exchangeGoogleTicket(ticket: String): AuthPayloadDto = executeJson {
        httpClient.post("$cleanBase/api/auth/google/exchange") {
            contentType(ContentType.Application.Json)
            header("X-BandPilot-App", appVersionHeader)
            setBody(GoogleTicketExchangeRequestDto(ticket = ticket))
        }
    }

    override suspend fun startPhoneLogin(phone: String): PhoneLoginStartResponseDto = executeJson {
        httpClient.post("$cleanBase/api/auth/login/phone/start") {
            contentType(ContentType.Application.Json)
            header("X-BandPilot-App", appVersionHeader)
            setBody(PhoneLoginStartRequestDto(phone = phone))
        }
    }

    override suspend fun verifyPhoneLogin(
        challengeId: String?,
        phone: String,
        code: String
    ): AuthPayloadDto = executeJson {
        httpClient.post("$cleanBase/api/auth/login/phone/verify") {
            contentType(ContentType.Application.Json)
            header("X-BandPilot-App", appVersionHeader)
            setBody(PhoneLoginVerifyRequestDto(challengeId = challengeId, phone = phone, code = code))
        }
    }

    override suspend fun fetchAuthMe(tokenOverride: String?): AuthPayloadDto = executeJson {
        val token = tokenOverride ?: tokenProvider()
        httpClient.get("$cleanBase/api/auth/me") {
            header("X-BandPilot-App", appVersionHeader)
            if (!token.isNullOrBlank()) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
    }

    override suspend fun startGoogleLink(): GoogleLinkStartResponseDto = executeJson {
        httpClient.post("$cleanBase/api/auth/google/link-start") {
            applyAuthHeaders()
        }
    }

    override suspend fun sendEmailVerificationCode(email: String?): OtpChallengeDto = executeJson {
        httpClient.post("$cleanBase/api/auth/email/send") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(EmailSendRequestDto(email = email))
        }
    }

    override suspend fun verifyEmailCode(challengeId: String?, code: String): AuthPayloadDto = executeJson {
        httpClient.post("$cleanBase/api/auth/email/verify") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(OtpVerifyRequestDto(challengeId = challengeId, code = code))
        }
    }

    override suspend fun sendPhoneOtp(phone: String?): OtpChallengeDto = executeJson {
        httpClient.post("$cleanBase/api/auth/phone/send") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(PhoneSendRequestDto(phone = phone))
        }
    }

    override suspend fun verifyPhoneOtp(
        challengeId: String?,
        phone: String?,
        code: String
    ): AuthPayloadDto = executeJson {
        httpClient.post("$cleanBase/api/auth/phone/verify") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(PhoneVerifyRequestDto(challengeId = challengeId, phone = phone, code = code))
        }
    }

    override suspend fun logout() {
        val token = tokenProvider()
        if (token.isNullOrBlank()) return
        runCatching {
            httpClient.post("$cleanBase/api/auth/logout") {
                applyAuthHeaders()
            }
        }
    }

    override suspend fun fetchBootstrap(): BootstrapPayloadDto = executeJson {
        httpClient.get("$cleanBase/api/bootstrap") {
            applyAuthHeaders()
        }
    }

    override suspend fun fetchPrompts(): PromptsPayloadDto = executeJson {
        httpClient.get("$cleanBase/api/prompts") {
            applyAuthHeaders()
        }
    }

    override suspend fun fetchAttemptById(attemptId: Long): AttemptResponseDto = executeJson {
        httpClient.get("$cleanBase/api/attempts/$attemptId") {
            applyAuthHeaders()
        }
    }

    override suspend fun gradeSession(request: GradeSessionRequestDto): GradeSessionResponseDto = executeJson {
        httpClient.post("$cleanBase/api/sessions/grade") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    override suspend fun saveMistake(request: SaveMistakeRequestDto): SaveMistakeResponseDto = executeJson {
        httpClient.post("$cleanBase/api/mistakes") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    override suspend fun saveMistakesBulk(request: BulkMistakeRequestDto): BulkMistakeResponseDto = executeJson {
        httpClient.post("$cleanBase/api/mistakes/bulk") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    override suspend fun deleteMistake(id: Long): OkBootstrapResponseDto = executeJson {
        httpClient.delete("$cleanBase/api/mistakes/$id") {
            applyAuthHeaders()
        }
    }

    override suspend fun acknowledgeAward(awardId: String): OkBootstrapResponseDto = executeJson {
        val encoded = URLEncoder.encode(awardId, Charsets.UTF_8.name())
        httpClient.post("$cleanBase/api/awards/$encoded/acknowledge") {
            applyAuthHeaders()
        }
    }

    override suspend fun updateSettings(request: UpdateSettingsRequestDto): BootstrapPayloadDto = executeJson {
        httpClient.put("$cleanBase/api/settings") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    override suspend fun updateProfile(request: UpdateProfileRequestDto): BootstrapPayloadDto = executeJson {
        httpClient.put("$cleanBase/api/profile") {
            applyAuthHeaders()
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    override suspend fun clearStudyData(): BootstrapPayloadDto = executeJson {
        httpClient.delete("$cleanBase/api/user/study-data") {
            applyAuthHeaders()
        }
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyAuthHeaders() {
        header("X-BandPilot-App", appVersionHeader)
        val token = tokenProvider()
        if (!token.isNullOrBlank()) {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
    }

    private suspend inline fun <reified T> executeJson(crossinline block: suspend () -> HttpResponse): T {
        val response = try {
            block()
        } catch (io: IOException) {
            throw BffApiException.NetworkUnavailable(
                "Unable to reach Abend server at $cleanBase. Check your connection and retry.",
                io
            )
        } catch (t: Throwable) {
            if (t is BffApiException) throw t
            throw BffApiException.NetworkUnavailable(
                t.message ?: "Request failed before reaching the Abend server.",
                t
            )
        }

        val rawBody = response.bodyAsText()
        if (response.status.value in 200..299) {
            return json.decodeFromString<T>(rawBody)
        }

        val errorDto = runCatching { json.decodeFromString<BffErrorDto>(rawBody) }.getOrNull()
        val message = errorDto?.error ?: "Server request failed (HTTP ${response.status.value})."
        val errorCode = errorDto?.errorCode

        when (response.status) {
            HttpStatusCode.Unauthorized -> throw BffApiException.Unauthenticated(message)
            HttpStatusCode.Forbidden -> {
                if (errorCode == "MFA_REQUIRED") {
                    throw BffApiException.MfaRequired(
                        message = message,
                        nextStep = errorDto.nextStep ?: NextAuthStepDto.VERIFY_EMAIL
                    )
                }
                throw BffApiException.ServerError(message, errorCode, response.status.value)
            }
            HttpStatusCode.TooManyRequests -> throw BffApiException.RateLimited(message)
            HttpStatusCode.Conflict -> throw BffApiException.Conflict(message, errorCode)
            HttpStatusCode.NotFound -> throw BffApiException.NotFound(message, errorCode)
            else -> throw BffApiException.ServerError(message, errorCode, response.status.value)
        }
    }
}
