package com.pulsetv.twitch

import com.pulsetv.twitch.data.auth.DevicePollResult
import com.pulsetv.twitch.data.auth.TwitchAuthService
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TwitchAuthServiceTest {

    private val authService = TwitchAuthService(
        httpClient = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true },
    )

    @Test
    fun parseErrorMessage_extractsTwitchErrorJson() {
        val raw = """{"status":400,"message":"authorization_pending"}"""
        assertEquals("authorization_pending", authService.parseErrorMessage(raw))
    }

    @Test
    fun classifyPollError_mapsKnownStates() {
        assertEquals(
            DevicePollResult.Pending,
            authService.classifyPollError(400, "authorization_pending"),
        )
        assertEquals(
            DevicePollResult.SlowDown,
            authService.classifyPollError(400, "slow_down"),
        )
        assertEquals(
            DevicePollResult.Expired,
            authService.classifyPollError(400, "invalid device code"),
        )
        val unknown = authService.classifyPollError(500, "server error")
        assertTrue(unknown is DevicePollResult.Error)
    }
}
