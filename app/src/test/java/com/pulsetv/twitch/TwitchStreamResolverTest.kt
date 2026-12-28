package com.pulsetv.twitch

import com.pulsetv.twitch.data.stream.TwitchStreamResolver
import com.pulsetv.twitch.ui.auth.extractTwitchAuthToken
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TwitchStreamResolverTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val resolver = TwitchStreamResolver(
        httpClient = OkHttpClient(),
        json = json,
    )

    @Test
    fun parsePlaybackAccessToken_extractsTokenAndSignature() {
        val sampleJson = """
            {
              "data": {
                "streamPlaybackAccessToken": {
                  "value": "{\"channel\":\"shroud\",\"expires\":1799999999}",
                  "signature": "abc123def456",
                  "__typename": "PlaybackAccessToken"
                }
              }
            }
        """.trimIndent()

        val parsed = resolver.parsePlaybackAccessToken(sampleJson)
        assertNotNull(parsed)
        assertEquals("abc123def456", parsed?.signature)
        assertTrue(parsed?.value?.contains("shroud") == true)
    }

    @Test
    fun parsePlaybackAccessToken_returnsNullWhenOfflineOrEmpty() {
        val emptyJson = """{"data":{"streamPlaybackAccessToken":null}}"""
        assertNull(resolver.parsePlaybackAccessToken(emptyJson))
        assertNull(resolver.parsePlaybackAccessToken(""))
    }

    @Test
    fun buildUsherPlaylistUrl_encodesRequiredParameters() {
        val url = resolver.buildUsherPlaylistUrl(
            channelLogin = "Shroud",
            tokenValue = "{\"channel\":\"shroud\"}",
            signature = "deadbeef",
            lowLatencyEnabled = true,
            randomSeed = 123456,
        )

        assertTrue(url.startsWith("https://usher.ttvnw.net/api/v2/channel/hls/shroud.m3u8?"))
        assertTrue(url.contains("allow_source=true"))
        assertTrue(url.contains("fast_bread=true"))
        assertTrue(url.contains("sig=deadbeef"))
        assertTrue(url.contains("p=123456"))
        assertTrue(url.contains("supported_codecs="))
        assertTrue(url.contains("playlist_include_framerate=true"))
    }

    @Test
    fun extractTwitchAuthToken_parsesCookieHeader() {
        val cookie = "unique_id=abc; auth-token=abcdef1234567890xyz; twitch.lohp.countryCode=RU"
        assertEquals("abcdef1234567890xyz", extractTwitchAuthToken(cookie))
        assertNull(extractTwitchAuthToken("unique_id=abc; other=1"))
        assertNull(extractTwitchAuthToken(""))
    }
}
