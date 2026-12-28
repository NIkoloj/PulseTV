package com.pulsetv.twitch.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class UnauthorizedException(message: String = "Twitch token expired or invalid") : IOException(message)

class TwitchApiClient(
    private val httpClient: OkHttpClient,
    private val json: Json,
    private val clientId: String,
) {
    companion object {
        private val HELIX_BASE: HttpUrl = "https://api.twitch.tv/helix".toHttpUrl()
    }

    suspend fun getCurrentUser(accessToken: String): HelixUserDto {
        val url = HELIX_BASE.newBuilder().addPathSegment("users").build()
        val response = get(url, accessToken, HelixListResponse.serializer(HelixUserDto.serializer()))
        return response.data.firstOrNull()
            ?: throw IOException("Не удалось получить профиль пользователя Twitch")
    }

    suspend fun getUsersByIds(accessToken: String, userIds: List<String>): List<HelixUserDto> {
        if (userIds.isEmpty()) return emptyList()
        val results = mutableListOf<HelixUserDto>()
        userIds.distinct().chunked(100).forEach { chunk ->
            val builder = HELIX_BASE.newBuilder().addPathSegment("users")
            chunk.forEach { id -> builder.addQueryParameter("id", id) }
            val response = get(builder.build(), accessToken, HelixListResponse.serializer(HelixUserDto.serializer()))
            results += response.data
        }
        return results
    }

    suspend fun getFollowedLiveStreams(
        accessToken: String,
        userId: String,
        first: Int = 100,
    ): List<HelixStreamDto> {
        val url = HELIX_BASE.newBuilder()
            .addPathSegments("streams/followed")
            .addQueryParameter("user_id", userId)
            .addQueryParameter("first", first.coerceIn(1, 100).toString())
            .build()
        return get(url, accessToken, HelixListResponse.serializer(HelixStreamDto.serializer())).data
    }

    suspend fun getFollowedChannels(
        accessToken: String,
        userId: String,
        first: Int = 100,
    ): List<HelixFollowedChannelDto> {
        val url = HELIX_BASE.newBuilder()
            .addPathSegments("channels/followed")
            .addQueryParameter("user_id", userId)
            .addQueryParameter("first", first.coerceIn(1, 100).toString())
            .build()
        return get(url, accessToken, HelixListResponse.serializer(HelixFollowedChannelDto.serializer())).data
    }

    suspend fun getTopGames(accessToken: String, first: Int = 24): List<HelixGameDto> {
        val url = HELIX_BASE.newBuilder()
            .addPathSegments("games/top")
            .addQueryParameter("first", first.coerceIn(1, 100).toString())
            .build()
        return get(url, accessToken, HelixListResponse.serializer(HelixGameDto.serializer())).data
    }

    suspend fun getTopStreams(
        accessToken: String,
        gameId: String? = null,
        languages: List<String> = emptyList(),
        first: Int = 36,
    ): List<HelixStreamDto> {
        val builder = HELIX_BASE.newBuilder()
            .addPathSegment("streams")
            .addQueryParameter("first", first.coerceIn(1, 100).toString())
        if (!gameId.isNullOrBlank()) {
            builder.addQueryParameter("game_id", gameId)
        }
        languages.filter { it.isNotBlank() }.distinct().take(10).forEach { lang ->
            builder.addQueryParameter("language", lang.lowercase())
        }
        return get(builder.build(), accessToken, HelixListResponse.serializer(HelixStreamDto.serializer())).data
    }

    suspend fun getLiveStreamsByLogins(
        accessToken: String,
        userLogins: List<String>,
    ): List<HelixStreamDto> {
        val cleanLogins = userLogins.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
        if (cleanLogins.isEmpty()) return emptyList()
        val results = mutableListOf<HelixStreamDto>()
        cleanLogins.chunked(100).forEach { chunk ->
            val builder = HELIX_BASE.newBuilder().addPathSegment("streams")
            chunk.forEach { login -> builder.addQueryParameter("user_login", login) }
            val response = get(builder.build(), accessToken, HelixListResponse.serializer(HelixStreamDto.serializer()))
            results += response.data
        }
        return results
    }

    suspend fun getLiveStreamsByGameIds(
        accessToken: String,
        gameIds: List<String>,
        languages: List<String> = emptyList(),
        first: Int = 24,
    ): List<HelixStreamDto> {
        val cleanIds = gameIds.filter { it.isNotBlank() }.distinct().take(10)
        if (cleanIds.isEmpty()) return emptyList()
        val builder = HELIX_BASE.newBuilder()
            .addPathSegment("streams")
            .addQueryParameter("first", first.coerceIn(1, 100).toString())
        cleanIds.forEach { id -> builder.addQueryParameter("game_id", id) }
        languages.filter { it.isNotBlank() }.distinct().take(10).forEach { lang ->
            builder.addQueryParameter("language", lang.lowercase())
        }
        return get(builder.build(), accessToken, HelixListResponse.serializer(HelixStreamDto.serializer())).data
    }

    suspend fun searchChannels(
        accessToken: String,
        query: String,
        liveOnly: Boolean = false,
        first: Int = 30,
    ): List<HelixSearchChannelDto> {
        val url = HELIX_BASE.newBuilder()
            .addPathSegments("search/channels")
            .addQueryParameter("query", query.trim())
            .addQueryParameter("live_only", liveOnly.toString())
            .addQueryParameter("first", first.coerceIn(1, 100).toString())
            .build()
        return get(url, accessToken, HelixListResponse.serializer(HelixSearchChannelDto.serializer())).data
    }

    private suspend fun <T> get(
        url: HttpUrl,
        accessToken: String,
        serializer: KSerializer<T>,
    ): T = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .header("Client-Id", clientId)
            .header("Accept", "application/json")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code == 401) {
                throw UnauthorizedException("HTTP 401: $raw")
            }
            if (!response.isSuccessful) {
                throw IOException("Twitch API error (${response.code}): ${raw.take(180)}")
            }
            json.decodeFromString(serializer, raw)
        }
    }
}
