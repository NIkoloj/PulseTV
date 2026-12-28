package com.pulsetv.twitch.data.stream

import com.pulsetv.twitch.domain.model.ResolvedStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import kotlin.random.Random

@Serializable
private data class GqlRequestBody(
    val operationName: String,
    val variables: GqlPlaybackVariables,
    val query: String,
)

@Serializable
private data class GqlPlaybackVariables(
    val isLive: Boolean,
    val login: String,
    val isVod: Boolean,
    val vodID: String,
    val playerType: String,
)

@Serializable
internal data class GqlPlaybackResponse(
    val data: GqlPlaybackData? = null,
)

@Serializable
internal data class GqlPlaybackData(
    val streamPlaybackAccessToken: PlaybackAccessTokenDto? = null,
)

@Serializable
internal data class PlaybackAccessTokenDto(
    val value: String = "",
    val signature: String = "",
)

class TwitchStreamResolver(
    private val httpClient: OkHttpClient,
    private val json: Json,
) {
    companion object {
        private const val GQL_ENDPOINT = "https://gql.twitch.tv/gql"
        // Public Twitch web player Client-ID used for PlaybackAccessToken resolution.
        private const val PUBLIC_WEB_CLIENT_ID = "kimne78kx3ncx6brgo4mv6wki5h1ko"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private const val PLAYBACK_TOKEN_QUERY =
            "query PlaybackAccessToken(\$login: String!, \$isLive: Boolean!, \$vodID: ID!, \$isVod: Boolean!, \$playerType: String!) {" +
                " streamPlaybackAccessToken(channelName: \$login, params: {platform: \"web\", playerBackend: \"mediaplayer\", playerType: \$playerType}) @include(if: \$isLive) {" +
                " value signature" +
                " }" +
                "}"
    }

    suspend fun resolveLiveStream(
        channelLogin: String,
        lowLatencyEnabled: Boolean = true,
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val cleanLogin = channelLogin.trim().lowercase()
        require(cleanLogin.isNotEmpty()) { "Channel login cannot be blank" }

        val token = fetchAccessToken(cleanLogin, playerType = "embed")
            ?: fetchAccessToken(cleanLogin, playerType = "site")
            ?: throw IOException("Не удалось получить поток для канала $cleanLogin (возможно, стрим оффлайн)")

        val playlistUrl = buildUsherPlaylistUrl(
            channelLogin = cleanLogin,
            tokenValue = token.value,
            signature = token.signature,
            lowLatencyEnabled = lowLatencyEnabled,
            randomSeed = Random.nextInt(100_000, 9_999_999),
        )

        ResolvedStream(
            channelLogin = cleanLogin,
            hlsPlaylistUrl = playlistUrl,
            lowLatencyEnabled = lowLatencyEnabled,
        )
    }

    private fun fetchAccessToken(channelLogin: String, playerType: String): PlaybackAccessTokenDto? {
        val payload = GqlRequestBody(
            operationName = "PlaybackAccessToken",
            variables = GqlPlaybackVariables(
                isLive = true,
                login = channelLogin,
                isVod = false,
                vodID = "",
                playerType = playerType,
            ),
            query = PLAYBACK_TOKEN_QUERY,
        )

        val request = Request.Builder()
            .url(GQL_ENDPOINT)
            .header("Client-ID", PUBLIC_WEB_CLIENT_ID)
            .header("Accept", "application/json")
            .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val raw = response.body?.string().orEmpty()
            return parsePlaybackAccessToken(raw)
        }
    }

    internal fun parsePlaybackAccessToken(rawJson: String): PlaybackAccessTokenDto? {
        if (rawJson.isBlank()) return null
        val parsed = runCatching {
            json.decodeFromString<GqlPlaybackResponse>(rawJson)
        }.getOrNull() ?: return null
        val token = parsed.data?.streamPlaybackAccessToken ?: return null
        return token.takeIf { it.value.isNotBlank() && it.signature.isNotBlank() }
    }

    internal fun buildUsherPlaylistUrl(
        channelLogin: String,
        tokenValue: String,
        signature: String,
        lowLatencyEnabled: Boolean,
        randomSeed: Int,
    ): String {
        val base = "https://usher.ttvnw.net/api/channel/hls/${channelLogin.lowercase()}.m3u8".toHttpUrl()
        return base.newBuilder()
            .addQueryParameter("acmb", "e30=")
            .addQueryParameter("allow_source", "true")
            .addQueryParameter("allow_audio_only", "true")
            .addQueryParameter("allow_spectre", "true")
            .addQueryParameter("fast_bread", lowLatencyEnabled.toString())
            .addQueryParameter("p", randomSeed.toString())
            .addQueryParameter("player_backend", "mediaplayer")
            .addQueryParameter("playlist_include_framerate", "true")
            .addQueryParameter("reassignments_supported", "true")
            .addQueryParameter("sig", signature)
            .addQueryParameter("token", tokenValue)
            .build()
            .toString()
    }
}
