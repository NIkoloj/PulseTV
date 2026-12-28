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
private data class GqlPersistedRequestBody(
    val operationName: String,
    val variables: GqlPlaybackVariables,
    val extensions: GqlExtensions,
)

@Serializable
private data class GqlPlaybackVariables(
    val isLive: Boolean,
    val login: String,
    val isVod: Boolean,
    val vodID: String,
    val playerType: String,
    val platform: String = "web",
)

@Serializable
private data class GqlExtensions(
    val persistedQuery: GqlPersistedQuery,
)

@Serializable
private data class GqlPersistedQuery(
    val version: Int = 1,
    val sha256Hash: String,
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
    private val supportedCodecsProvider: () -> String = { "av1,h265,h264" },
) {
    companion object {
        private const val GQL_ENDPOINT = "https://gql.twitch.tv/gql"
        private const val PUBLIC_WEB_CLIENT_ID = "kimne78kx3ncx6brgo4mv6wki5h1ko"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        // Persisted query SHA-256 hashes for Twitch PlaybackAccessToken
        private val PLAYBACK_TOKEN_HASHES = listOf(
            "ed230aa1e33e07eebb8928504583da78a5173989fadfb1ac94be06a04f3cdbe9",
            "0828119ded1c13477966434e15800ff57ddacf13ba1911c129dc2200705b0712",
        )
    }

    suspend fun resolveLiveStream(
        channelLogin: String,
        lowLatencyEnabled: Boolean = true,
        webAuthToken: String? = null,
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val cleanLogin = channelLogin.trim().lowercase()
        require(cleanLogin.isNotEmpty()) { "Channel login cannot be blank" }

        val codecs = supportedCodecsProvider().ifBlank { "h264" }
        val cleanWebToken = webAuthToken?.trim()?.takeIf { it.isNotBlank() }

        // When signed in with Twitch web session, try authenticated "site" first to unlock 1440p/4K + Turbo/Sub.
        // Always include anonymous fallback so an expired cookie never blocks playback.
        val attempts: List<Pair<String, String?>> = buildList {
            if (cleanWebToken != null) {
                add("site" to cleanWebToken)
                add("embed" to cleanWebToken)
            }
            add("embed" to null)
            add("site" to null)
        }

        var lastHttpCode = 0
        for ((playerType, authToken) in attempts) {
            val token = fetchAccessToken(cleanLogin, playerType, authToken) ?: continue
            val seed = Random.nextInt(100_000, 9_999_999)

            // Prefer official Twitch Usher v2, fallback to v1 if needed
            for (apiPath in listOf("api/v2/channel/hls", "api/channel/hls")) {
                val url = buildUsherPlaylistUrl(
                    channelLogin = cleanLogin,
                    tokenValue = token.value,
                    signature = token.signature,
                    lowLatencyEnabled = lowLatencyEnabled,
                    randomSeed = seed,
                    apiPath = apiPath,
                    supportedCodecs = codecs,
                )
                val status = probePlaylistStatus(url)
                if (status == 200) {
                    return@withContext ResolvedStream(
                        channelLogin = cleanLogin,
                        hlsPlaylistUrl = url,
                        lowLatencyEnabled = lowLatencyEnabled,
                    )
                }
                lastHttpCode = status
                if (status == 404) {
                    throw IOException("Канал $cleanLogin сейчас не в эфире")
                }
            }
        }

        val reason = when (lastHttpCode) {
            403 -> "доступ к потоку ограничен Twitch (403)"
            404 -> "канал сейчас не в эфире"
            0 -> "не удалось получить токен воспроизведения"
            else -> "ошибка сервера Twitch (HTTP $lastHttpCode)"
        }
        throw IOException("Не удалось запустить $cleanLogin: $reason")
    }

    private fun fetchAccessToken(
        channelLogin: String,
        playerType: String,
        webAuthToken: String?,
    ): PlaybackAccessTokenDto? {
        for (hash in PLAYBACK_TOKEN_HASHES) {
            val payload = GqlPersistedRequestBody(
                operationName = "PlaybackAccessToken",
                variables = GqlPlaybackVariables(
                    isLive = true,
                    login = channelLogin,
                    isVod = false,
                    vodID = "",
                    playerType = playerType,
                    platform = "web",
                ),
                extensions = GqlExtensions(
                    persistedQuery = GqlPersistedQuery(version = 1, sha256Hash = hash),
                ),
            )

            val builder = Request.Builder()
                .url(GQL_ENDPOINT)
                .header("Client-ID", PUBLIC_WEB_CLIENT_ID)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))

            if (!webAuthToken.isNullOrBlank()) {
                builder.header("Authorization", "OAuth $webAuthToken")
            }

            val token = runCatching {
                httpClient.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    parsePlaybackAccessToken(response.body?.string().orEmpty())
                }
            }.getOrNull()

            if (token != null) return token
        }
        return null
    }

    private fun probePlaylistStatus(playlistUrl: String): Int {
        val request = Request.Builder()
            .url(playlistUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/x-mpegURL, application/vnd.apple.mpegurl, */*")
            .get()
            .build()
        return runCatching {
            httpClient.newCall(request).execute().use { it.code }
        }.getOrDefault(0)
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
        apiPath: String = "api/v2/channel/hls",
        supportedCodecs: String = "av1,h265,h264",
    ): String {
        val base = "https://usher.ttvnw.net/$apiPath/${channelLogin.lowercase()}.m3u8".toHttpUrl()
        return base.newBuilder()
            .addQueryParameter("acmb", "e30=")
            .addQueryParameter("allow_source", "true")
            .addQueryParameter("allow_audio_only", "true")
            .addQueryParameter("fast_bread", lowLatencyEnabled.toString())
            .addQueryParameter("p", randomSeed.toString())
            .addQueryParameter("platform", "web")
            .addQueryParameter("player_backend", "mediaplayer")
            .addQueryParameter("playlist_include_framerate", "true")
            .addQueryParameter("reassignments_supported", "true")
            .addQueryParameter("sig", signature)
            .addQueryParameter("supported_codecs", supportedCodecs)
            .addQueryParameter("token", tokenValue)
            .build()
            .toString()
    }
}
