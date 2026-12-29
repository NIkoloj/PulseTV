package com.pulsetv.twitch.data.auth

import com.pulsetv.twitch.domain.model.DeviceCodeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

@Serializable
data class DeviceCodeResponseDto(
    @SerialName("device_code") val deviceCode: String,
    @SerialName("user_code") val userCode: String,
    @SerialName("verification_uri") val verificationUri: String,
    @SerialName("verification_uri_complete") val verificationUriComplete: String? = null,
    @SerialName("expires_in") val expiresIn: Int = 1800,
    @SerialName("interval") val interval: Int = 5,
)

@Serializable
data class TokenResponseDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String = "",
    @SerialName("expires_in") val expiresIn: Long = 14_400L,
    @SerialName("token_type") val tokenType: String = "bearer",
)

@Serializable
data class AuthErrorDto(
    val status: Int = 400,
    val message: String = "",
)

sealed interface DevicePollResult {
    data object Pending : DevicePollResult
    data object SlowDown : DevicePollResult
    data object Expired : DevicePollResult
    data class Authorized(val token: TokenResponseDto) : DevicePollResult
    data class Error(val message: String) : DevicePollResult
}

/**
 * Thrown ONLY when Twitch explicitly rejects the refresh token (HTTP 400 / 401),
 * never on transient network errors, DNS failures, timeouts, or 5xx responses.
 */
class RefreshTokenRevokedException(message: String) : IOException(message)

class TwitchAuthService(
    private val httpClient: OkHttpClient,
    private val json: Json,
) {
    companion object {
        private const val DEVICE_ENDPOINT = "https://id.twitch.tv/oauth2/device"
        private const val TOKEN_ENDPOINT = "https://id.twitch.tv/oauth2/token"
        private const val REVOKE_ENDPOINT = "https://id.twitch.tv/oauth2/revoke"
        private const val DEVICE_GRANT_TYPE = "urn:ietf:params:oauth:grant-type:device_code"
        const val REQUIRED_SCOPES = "user:read:follows"
    }

    suspend fun requestDeviceCode(
        clientId: String,
        scopes: String = REQUIRED_SCOPES,
    ): DeviceCodeInfo = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("scopes", scopes)
            .build()

        val request = Request.Builder()
            .url(DEVICE_ENDPOINT)
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = parseErrorMessage(raw).ifBlank { "HTTP ${response.code}" }
                throw IOException("Не удалось запросить код входа Twitch: $errMsg")
            }
            val dto = json.decodeFromString<DeviceCodeResponseDto>(raw)
            val completeUri = dto.verificationUriComplete?.takeIf { it.isNotBlank() }
                ?: "${dto.verificationUri.trimEnd('/')}?public=true&device-code=${dto.userCode}"
            DeviceCodeInfo(
                deviceCode = dto.deviceCode,
                userCode = dto.userCode,
                verificationUri = dto.verificationUri,
                verificationUriComplete = completeUri,
                expiresInSeconds = dto.expiresIn,
                intervalSeconds = dto.interval.coerceAtLeast(3),
            )
        }
    }

    suspend fun pollDeviceToken(
        clientId: String,
        deviceCode: String,
        scopes: String = REQUIRED_SCOPES,
    ): DevicePollResult = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("device_code", deviceCode)
            .add("grant_type", DEVICE_GRANT_TYPE)
            .add("scopes", scopes)
            .build()

        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.isSuccessful) {
                val token = json.decodeFromString<TokenResponseDto>(raw)
                return@withContext DevicePollResult.Authorized(token)
            }
            classifyPollError(response.code, parseErrorMessage(raw))
        }
    }

    suspend fun refreshAccessToken(
        clientId: String,
        refreshToken: String,
    ): TokenResponseDto = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()

        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = parseErrorMessage(raw).ifBlank { "HTTP ${response.code}" }
                if (response.code == 400 || response.code == 401) {
                    throw RefreshTokenRevokedException("Токен обновления недействителен: $errMsg")
                }
                throw IOException("Временная ошибка обновления токена Twitch: $errMsg")
            }
            json.decodeFromString<TokenResponseDto>(raw)
        }
    }

    suspend fun revokeToken(clientId: String, accessToken: String) = withContext(Dispatchers.IO) {
        runCatching {
            val body = FormBody.Builder()
                .add("client_id", clientId)
                .add("token", accessToken)
                .build()
            val request = Request.Builder()
                .url(REVOKE_ENDPOINT)
                .post(body)
                .build()
            httpClient.newCall(request).execute().close()
        }
    }

    internal fun parseErrorMessage(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return runCatching {
            json.decodeFromString<AuthErrorDto>(rawBody).message
        }.getOrDefault(rawBody.take(120))
    }

    internal fun classifyPollError(httpCode: Int, message: String): DevicePollResult {
        val normalized = message.lowercase()
        return when {
            "authorization_pending" in normalized -> DevicePollResult.Pending
            "slow_down" in normalized -> DevicePollResult.SlowDown
            "expired" in normalized || "invalid device code" in normalized -> DevicePollResult.Expired
            httpCode == 400 && normalized.isBlank() -> DevicePollResult.Pending
            else -> DevicePollResult.Error(message.ifBlank { "Ошибка авторизации ($httpCode)" })
        }
    }
}
