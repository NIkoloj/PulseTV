package com.pulsetv.twitch.data.repository

import com.pulsetv.twitch.data.api.HelixStreamDto
import com.pulsetv.twitch.data.api.TwitchApiClient
import com.pulsetv.twitch.data.api.UnauthorizedException
import com.pulsetv.twitch.data.auth.AuthStore
import com.pulsetv.twitch.data.auth.DevicePollResult
import com.pulsetv.twitch.data.auth.RefreshTokenRevokedException
import com.pulsetv.twitch.data.auth.TwitchAuthService
import com.pulsetv.twitch.data.stream.TwitchStreamResolver
import com.pulsetv.twitch.domain.model.AuthSession
import com.pulsetv.twitch.domain.model.ChannelFeedItem
import com.pulsetv.twitch.domain.model.DeviceCodeInfo
import com.pulsetv.twitch.domain.model.FollowedChannel
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.QualityPreference
import com.pulsetv.twitch.domain.model.ResolvedStream
import com.pulsetv.twitch.domain.model.SearchChannelResult
import com.pulsetv.twitch.domain.model.TwitchGame
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.domain.model.UserProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class FollowingFeed(
    val myLiveChannels: List<ChannelFeedItem>,
    val recommendedStreams: List<TwitchStream>,
    val offlineChannels: List<FollowedChannel>,
)

class TwitchRepository(
    private val clientId: String,
    private val authStore: AuthStore,
    private val authService: TwitchAuthService,
    private val apiClient: TwitchApiClient,
    private val streamResolver: TwitchStreamResolver,
) {
    val hasClientId: Boolean get() = clientId.isNotBlank()

    val sessionFlow: Flow<AuthSession?> = authStore.sessionFlow
    val preferencesFlow: Flow<PlayerPreferences> = authStore.preferencesFlow
    val pinnedLoginsFlow: Flow<Set<String>> = authStore.pinnedLoginsFlow
    val webAuthTokenFlow: Flow<String?> = authStore.webAuthTokenFlow

    suspend fun ensureStorageMigrated() = authStore.migrateLegacyIfNeeded()

    private val _liveFollowedCache = MutableStateFlow<List<TwitchStream>>(emptyList())
    val liveFollowedCache: StateFlow<List<TwitchStream>> = _liveFollowedCache.asStateFlow()

    private val avatarCache = ConcurrentHashMap<String, String>()
    private val refreshMutex = Mutex()

    suspend fun requestDeviceCode(): DeviceCodeInfo {
        check(hasClientId) { "TWITCH_CLIENT_ID не задан в local.properties" }
        return authService.requestDeviceCode(clientId)
    }

    suspend fun pollDeviceLogin(deviceCode: String): DevicePollResult {
        check(hasClientId) { "TWITCH_CLIENT_ID не задан в local.properties" }
        val result = authService.pollDeviceToken(clientId, deviceCode)
        if (result is DevicePollResult.Authorized) {
            val token = result.token
            val userDto = apiClient.getCurrentUser(token.accessToken)
            val expiresAt = System.currentTimeMillis() + (token.expiresIn * 1000L)
            val session = AuthSession(
                accessToken = token.accessToken,
                refreshToken = token.refreshToken,
                expiresAtEpochMs = expiresAt,
                user = UserProfile(
                    id = userDto.id,
                    login = userDto.login,
                    displayName = userDto.displayName,
                    avatarUrl = userDto.profileImageUrl,
                ),
            )
            authStore.saveSession(session)
        }
        return result
    }

    suspend fun logout() {
        val current = authStore.currentSession()
        authStore.clearSession()
        _liveFollowedCache.value = emptyList()
        if (current != null && hasClientId) {
            authService.revokeToken(clientId, current.accessToken)
        }
    }

    suspend fun setQualityPreference(quality: QualityPreference) =
        authStore.setQualityPreference(quality)

    suspend fun setLowLatencyEnabled(enabled: Boolean) =
        authStore.setLowLatencyEnabled(enabled)

    suspend fun setLivePreviewEnabled(enabled: Boolean) =
        authStore.setLivePreviewEnabled(enabled)

    suspend fun recordChannelWatch(stream: TwitchStream) {
        authStore.recordChannelWatch(stream)
    }

    suspend fun togglePinChannel(stream: TwitchStream): Boolean =
        authStore.togglePinChannel(stream)

    suspend fun saveWebAuthToken(token: String) =
        authStore.saveWebAuthToken(token)

    suspend fun clearWebAuthToken() =
        authStore.clearWebAuthToken()

    suspend fun loadFollowingFeed(): FollowingFeed = withValidSession { session ->
        coroutineScope {
            val liveDeferred = async {
                apiClient.getFollowedLiveStreams(session.accessToken, session.user.id)
            }
            val followedDeferred = async {
                apiClient.getFollowedChannels(session.accessToken, session.user.id)
            }
            val historyDeferred = async {
                authStore.currentWatchHistory()
            }

            val liveDtos = liveDeferred.await()
            val followedDtos = followedDeferred.await()
            val watchHistory = historyDeferred.await()

            val followedIds = followedDtos.map { it.broadcasterId }.toSet()
            val followedLogins = followedDtos.map { it.broadcasterLogin.lowercase() }.toSet()
            val liveFollowedIds = liveDtos.map { it.userId }.toSet()

            // Pinned & frequently watched channels that are NOT followed
            val nonFollowedHistory = watchHistory.filter { rec ->
                rec.userLogin.lowercase() !in followedLogins && rec.userId !in followedIds
            }
            val pinnedLogins = watchHistory.filter { it.pinned }.map { it.userLogin.lowercase() }.toSet()
            val historyRank = nonFollowedHistory.mapIndexed { idx, rec ->
                rec.userLogin.lowercase() to idx
            }.toMap()

            val historyLiveDeferred = async {
                if (nonFollowedHistory.isEmpty()) {
                    emptyList()
                } else {
                    runCatching {
                        apiClient.getLiveStreamsByLogins(
                            session.accessToken,
                            nonFollowedHistory.map { it.userLogin },
                        )
                    }.getOrDefault(emptyList())
                }
            }

            // Automatically detect preferred languages from followed streamers + device locale
            val streamerLanguages = liveDtos
                .map { it.language.lowercase() }
                .filter { it.isNotBlank() && it != "other" }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
                .take(2)
            val deviceLang = Locale.getDefault().language.lowercase().takeIf { it.length == 2 }
            val preferredLanguages = (streamerLanguages + listOfNotNull(deviceLang)).distinct().take(3)

            val topGameIds = liveDtos
                .map { it.gameId }
                .filter { it.isNotBlank() }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
                .take(5)

            val recommendedDeferred = async {
                runCatching {
                    val primary = if (topGameIds.isNotEmpty()) {
                        apiClient.getLiveStreamsByGameIds(
                            accessToken = session.accessToken,
                            gameIds = topGameIds,
                            languages = preferredLanguages,
                            first = 28,
                        )
                    } else {
                        apiClient.getTopStreams(
                            accessToken = session.accessToken,
                            languages = preferredLanguages,
                            first = 24,
                        )
                    }
                    // Fallback without game filter (keeping language filter!) if too few matches
                    if (primary.size >= 8) {
                        primary
                    } else {
                        val langTop = apiClient.getTopStreams(
                            accessToken = session.accessToken,
                            languages = preferredLanguages,
                            first = 20,
                        )
                        (primary + langTop).distinctBy { it.userId }
                    }
                }.getOrDefault(emptyList())
            }

            val historyLiveDtos = historyLiveDeferred.await()
            val historyLiveLogins = historyLiveDtos.map { it.userLogin.lowercase() }.toSet()
            val recommendedDtos = recommendedDeferred.await().filter { dto ->
                dto.userId !in followedIds &&
                    dto.userLogin.lowercase() !in followedLogins &&
                    dto.userLogin.lowercase() !in historyLiveLogins
            }

            val allNeededIds = (
                liveDtos.map { it.userId } +
                    followedDtos.map { it.broadcasterId } +
                    historyLiveDtos.map { it.userId } +
                    recommendedDtos.map { it.userId }
                ).distinct()
            ensureAvatarsCached(session.accessToken, allNeededIds)

            // Unified "My Live Channels": Pinned non-followed + Followed live + Watched history live
            val followedItems = liveDtos
                .sortedByDescending { it.viewerCount }
                .map { dto ->
                    val badge = if (dto.userLogin.lowercase() in pinnedLogins) "★ Закреплён" else null
                    ChannelFeedItem(
                        stream = dto.toDomain(avatarCache[dto.userId].orEmpty()),
                        badge = badge,
                    )
                }

            val historyItems = historyLiveDtos
                .sortedBy { historyRank[it.userLogin.lowercase()] ?: Int.MAX_VALUE }
                .map { dto ->
                    val isPinned = dto.userLogin.lowercase() in pinnedLogins
                    ChannelFeedItem(
                        stream = dto.toDomain(avatarCache[dto.userId].orEmpty()),
                        badge = if (isPinned) "★ Закреплён" else "Вы смотрели",
                    )
                }

            // Pinned channels come first, then followed live, then other recently watched live
            val pinnedNonFollowed = historyItems.filter { it.badge == "★ Закреплён" }
            val recentNonFollowed = historyItems.filter { it.badge != "★ Закреплён" }
            val myLiveChannels = pinnedNonFollowed + followedItems + recentNonFollowed

            val recommendedStreams = recommendedDtos
                .distinctBy { it.userId }
                .sortedByDescending { it.viewerCount }
                .take(20)
                .map { dto -> dto.toDomain(avatarCache[dto.userId].orEmpty()) }

            val offlineFollowed = followedDtos
                .filter { it.broadcasterId !in liveFollowedIds }
                .map { dto ->
                    FollowedChannel(
                        broadcasterId = dto.broadcasterId,
                        broadcasterLogin = dto.broadcasterLogin,
                        broadcasterName = dto.broadcasterName,
                        avatarUrl = avatarCache[dto.broadcasterId].orEmpty(),
                        isLive = false,
                    )
                }

            val offlineHistory = nonFollowedHistory
                .filter { it.userLogin.lowercase() !in historyLiveLogins }
                .take(15)
                .map { rec ->
                    FollowedChannel(
                        broadcasterId = rec.userId.ifBlank { rec.userLogin },
                        broadcasterLogin = rec.userLogin,
                        broadcasterName = rec.displayName,
                        avatarUrl = avatarCache[rec.userId] ?: rec.avatarUrl,
                        isLive = false,
                    )
                }

            _liveFollowedCache.value = myLiveChannels.map { it.stream }

            FollowingFeed(
                myLiveChannels = myLiveChannels,
                recommendedStreams = recommendedStreams,
                offlineChannels = offlineHistory + offlineFollowed,
            )
        }
    }

    suspend fun loadTopGames(): List<TwitchGame> = withValidSession { session ->
        apiClient.getTopGames(session.accessToken).map { dto ->
            TwitchGame(
                id = dto.id,
                name = dto.name,
                boxArtUrlTemplate = dto.boxArtUrl,
            )
        }
    }

    suspend fun loadTopStreams(gameId: String? = null): List<TwitchStream> = withValidSession { session ->
        val dtos = apiClient.getTopStreams(session.accessToken, gameId = gameId)
        ensureAvatarsCached(session.accessToken, dtos.map { it.userId })
        dtos.map { it.toDomain(avatarCache[it.userId].orEmpty()) }
    }

    suspend fun searchChannels(query: String): List<SearchChannelResult> = withValidSession { session ->
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withValidSession emptyList()
        apiClient.searchChannels(session.accessToken, query = trimmed)
            .sortedByDescending { it.isLive }
            .map { dto ->
                SearchChannelResult(
                    id = dto.id,
                    broadcasterLogin = dto.broadcasterLogin,
                    displayName = dto.displayName,
                    gameName = dto.gameName,
                    title = dto.title,
                    isLive = dto.isLive,
                    avatarUrl = dto.thumbnailUrl,
                )
            }
    }

    suspend fun resolveLiveStream(channelLogin: String): ResolvedStream {
        val prefs = authStore.currentPreferences()
        val webToken = authStore.currentWebAuthToken()
        return streamResolver.resolveLiveStream(
            channelLogin = channelLogin,
            lowLatencyEnabled = prefs.lowLatencyEnabled,
            webAuthToken = webToken,
        )
    }

    private suspend fun ensureAvatarsCached(accessToken: String, userIds: List<String>) {
        val missing = userIds.distinct().filter { it.isNotBlank() && !avatarCache.containsKey(it) }
        if (missing.isEmpty()) return
        runCatching {
            val users = apiClient.getUsersByIds(accessToken, missing)
            users.forEach { user ->
                avatarCache[user.id] = user.profileImageUrl
            }
        }
    }

    private sealed interface RefreshOutcome {
        data class Success(val session: AuthSession) : RefreshOutcome
        data class Revoked(val reason: String) : RefreshOutcome
        data class TransientError(val reason: String) : RefreshOutcome
    }

    private suspend fun <T> withValidSession(block: suspend (AuthSession) -> T): T {
        val current = authStore.currentSession()
            ?: throw UnauthorizedException("Сессия Twitch отсутствует")

        val activeSession = if (shouldProactivelyRefresh(current)) {
            when (val outcome = refreshSession(current)) {
                is RefreshOutcome.Success -> outcome.session
                is RefreshOutcome.Revoked, is RefreshOutcome.TransientError -> current
            }
        } else {
            current
        }

        return try {
            block(activeSession)
        } catch (_: UnauthorizedException) {
            when (val outcome = refreshSession(activeSession)) {
                is RefreshOutcome.Success -> block(outcome.session)
                is RefreshOutcome.Revoked -> {
                    // Clear session ONLY when Twitch explicitly rejected the refresh token (HTTP 400/401)
                    authStore.clearSession()
                    throw UnauthorizedException("Сессия истекла (${outcome.reason}). Войдите снова.")
                }
                is RefreshOutcome.TransientError -> {
                    // Never log the user out on temporary Wi-Fi / timeout / server hiccups!
                    throw IOException("Не удалось обновить сессию: ${outcome.reason}. Проверьте сеть и нажмите «Повторить».")
                }
            }
        }
    }

    private fun shouldProactivelyRefresh(session: AuthSession): Boolean {
        if (session.refreshToken.isBlank() || session.expiresAtEpochMs <= 0L) return false
        return System.currentTimeMillis() + 120_000L >= session.expiresAtEpochMs
    }

    private suspend fun refreshSession(stale: AuthSession): RefreshOutcome = refreshMutex.withLock {
        val latest = authStore.currentSession() ?: return RefreshOutcome.Revoked("сессия отсутствует")
        if (latest.accessToken != stale.accessToken) {
            return RefreshOutcome.Success(latest)
        }
        if (latest.refreshToken.isBlank()) {
            return RefreshOutcome.Revoked("отсутствует refresh token")
        }
        if (!hasClientId) {
            return RefreshOutcome.TransientError("не задан Client ID")
        }

        var lastTransient = "ошибка сети"
        repeat(2) { attempt ->
            try {
                val refreshed = authService.refreshAccessToken(clientId, latest.refreshToken)
                val newExpiry = System.currentTimeMillis() + (refreshed.expiresIn * 1000L)
                authStore.updateTokens(
                    accessToken = refreshed.accessToken,
                    refreshToken = refreshed.refreshToken,
                    expiresAtEpochMs = newExpiry,
                )
                return RefreshOutcome.Success(
                    latest.copy(
                        accessToken = refreshed.accessToken,
                        refreshToken = refreshed.refreshToken.ifBlank { latest.refreshToken },
                        expiresAtEpochMs = newExpiry,
                    )
                )
            } catch (revoked: RefreshTokenRevokedException) {
                return RefreshOutcome.Revoked(revoked.message ?: "токен отозван")
            } catch (io: IOException) {
                lastTransient = io.message ?: "нет сети"
                if (attempt == 0) {
                    kotlinx.coroutines.delay(800L)
                }
            }
        }
        return RefreshOutcome.TransientError(lastTransient)
    }

    private fun HelixStreamDto.toDomain(avatarUrl: String): TwitchStream = TwitchStream(
        id = id,
        userId = userId,
        userLogin = userLogin,
        userName = userName,
        gameId = gameId,
        gameName = gameName,
        title = title,
        viewerCount = viewerCount,
        startedAtIso = startedAt,
        thumbnailUrlTemplate = thumbnailUrl,
        avatarUrl = avatarUrl,
    )
}
