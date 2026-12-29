package com.pulsetv.twitch.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pulsetv.twitch.domain.model.AuthSession
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.QualityPreference
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.domain.model.UserProfile
import com.pulsetv.twitch.domain.model.WatchedChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Legacy DataStore kept solely for seamless one-time migration from v1.0–v1.3
private val Context.legacyPulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "pulsetv_store")

/**
 * Bulletproof synchronous disk-flushed session & preference storage for Android TV.
 * Uses SharedPreferences.commit() so tokens survive sudden TV standby, force-stop,
 * and process kills without ever dropping a freshly saved or refreshed session.
 */
class AuthStore(
    private val context: Context,
    private val json: Json,
) {
    private object Keys {
        const val MIGRATED_V2 = "migrated_from_datastore_v2"
        const val ACCESS_TOKEN = "access_token"
        const val REFRESH_TOKEN = "refresh_token"
        const val EXPIRES_AT = "expires_at_ms"
        const val USER_ID = "user_id"
        const val USER_LOGIN = "user_login"
        const val USER_DISPLAY_NAME = "user_display_name"
        const val USER_AVATAR = "user_avatar"
        const val QUALITY_PREF = "quality_pref"
        const val LOW_LATENCY = "low_latency"
        const val LIVE_PREVIEW = "live_preview"
        const val WATCH_HISTORY = "watch_history_v1"
        const val WEB_AUTH_TOKEN = "web_auth_token"
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("pulsetv_session_v2", Context.MODE_PRIVATE)

    private val _sessionFlow = MutableStateFlow(readSessionSync())
    val sessionFlow: Flow<AuthSession?> = _sessionFlow.asStateFlow()

    private val _preferencesFlow = MutableStateFlow(readPreferencesSync())
    val preferencesFlow: Flow<PlayerPreferences> = _preferencesFlow.asStateFlow()

    private val _webAuthTokenFlow = MutableStateFlow(readWebAuthTokenSync())
    val webAuthTokenFlow: Flow<String?> = _webAuthTokenFlow.asStateFlow()

    private val _watchHistoryFlow = MutableStateFlow(readWatchHistorySync())
    val watchHistoryFlow: Flow<List<WatchedChannel>> = _watchHistoryFlow.asStateFlow()

    val pinnedLoginsFlow: Flow<Set<String>> = _watchHistoryFlow.map { list ->
        list.filter { it.pinned }.map { it.userLogin.lowercase() }.toSet()
    }

    suspend fun migrateLegacyIfNeeded() {
        if (prefs.getBoolean(Keys.MIGRATED_V2, false)) return
        withContext(Dispatchers.IO) {
            if (prefs.getBoolean(Keys.MIGRATED_V2, false)) return@withContext
            runCatching {
                val old = context.legacyPulseDataStore.data.first()
                val oldToken = old[stringPreferencesKey(Keys.ACCESS_TOKEN)].orEmpty()
                val oldUserId = old[stringPreferencesKey(Keys.USER_ID)].orEmpty()
                val editor = prefs.edit()
                if (oldToken.isNotBlank() && oldUserId.isNotBlank() && _sessionFlow.value == null) {
                    editor.putString(Keys.ACCESS_TOKEN, oldToken)
                    editor.putString(Keys.REFRESH_TOKEN, old[stringPreferencesKey(Keys.REFRESH_TOKEN)].orEmpty())
                    editor.putLong(Keys.EXPIRES_AT, old[longPreferencesKey(Keys.EXPIRES_AT)] ?: 0L)
                    editor.putString(Keys.USER_ID, oldUserId)
                    editor.putString(Keys.USER_LOGIN, old[stringPreferencesKey(Keys.USER_LOGIN)].orEmpty())
                    editor.putString(Keys.USER_DISPLAY_NAME, old[stringPreferencesKey(Keys.USER_DISPLAY_NAME)].orEmpty())
                    editor.putString(Keys.USER_AVATAR, old[stringPreferencesKey(Keys.USER_AVATAR)].orEmpty())
                }
                old[stringPreferencesKey(Keys.QUALITY_PREF)]?.let { editor.putString(Keys.QUALITY_PREF, it) }
                old[booleanPreferencesKey(Keys.LOW_LATENCY)]?.let { editor.putBoolean(Keys.LOW_LATENCY, it) }
                old[stringPreferencesKey(Keys.WATCH_HISTORY)]?.let { editor.putString(Keys.WATCH_HISTORY, it) }
                old[stringPreferencesKey(Keys.WEB_AUTH_TOKEN)]?.let { editor.putString(Keys.WEB_AUTH_TOKEN, it) }
                editor.putBoolean(Keys.MIGRATED_V2, true)
                editor.commit()
            }.onFailure {
                prefs.edit().putBoolean(Keys.MIGRATED_V2, true).commit()
            }
            _sessionFlow.value = readSessionSync()
            _preferencesFlow.value = readPreferencesSync()
            _webAuthTokenFlow.value = readWebAuthTokenSync()
            _watchHistoryFlow.value = readWatchHistorySync()
        }
    }

    fun currentSession(): AuthSession? = _sessionFlow.value

    fun currentPreferences(): PlayerPreferences = _preferencesFlow.value

    fun currentWatchHistory(): List<WatchedChannel> = _watchHistoryFlow.value

    fun currentWebAuthToken(): String? = _webAuthTokenFlow.value

    suspend fun saveSession(session: AuthSession) = withContext(Dispatchers.IO) {
        prefs.edit()
            .putBoolean(Keys.MIGRATED_V2, true)
            .putString(Keys.ACCESS_TOKEN, session.accessToken)
            .putString(Keys.REFRESH_TOKEN, session.refreshToken)
            .putLong(Keys.EXPIRES_AT, session.expiresAtEpochMs)
            .putString(Keys.USER_ID, session.user.id)
            .putString(Keys.USER_LOGIN, session.user.login)
            .putString(Keys.USER_DISPLAY_NAME, session.user.displayName)
            .putString(Keys.USER_AVATAR, session.user.avatarUrl)
            .commit()
        _sessionFlow.value = session
    }

    suspend fun updateTokens(accessToken: String, refreshToken: String, expiresAtEpochMs: Long) =
        withContext(Dispatchers.IO) {
            val editor = prefs.edit()
                .putString(Keys.ACCESS_TOKEN, accessToken)
                .putLong(Keys.EXPIRES_AT, expiresAtEpochMs)
            if (refreshToken.isNotBlank()) {
                editor.putString(Keys.REFRESH_TOKEN, refreshToken)
            }
            editor.commit()
            _sessionFlow.value = readSessionSync()
        }

    suspend fun clearSession() = withContext(Dispatchers.IO) {
        prefs.edit()
            .remove(Keys.ACCESS_TOKEN)
            .remove(Keys.REFRESH_TOKEN)
            .remove(Keys.EXPIRES_AT)
            .remove(Keys.USER_ID)
            .remove(Keys.USER_LOGIN)
            .remove(Keys.USER_DISPLAY_NAME)
            .remove(Keys.USER_AVATAR)
            .remove(Keys.WEB_AUTH_TOKEN)
            .commit()
        _sessionFlow.value = null
        _webAuthTokenFlow.value = null
    }

    suspend fun saveWebAuthToken(token: String) = withContext(Dispatchers.IO) {
        val clean = token.trim()
        prefs.edit().putString(Keys.WEB_AUTH_TOKEN, clean).commit()
        _webAuthTokenFlow.value = clean.takeIf { it.isNotBlank() }
    }

    suspend fun clearWebAuthToken() = withContext(Dispatchers.IO) {
        prefs.edit().remove(Keys.WEB_AUTH_TOKEN).commit()
        _webAuthTokenFlow.value = null
    }

    suspend fun setQualityPreference(quality: QualityPreference) = withContext(Dispatchers.IO) {
        prefs.edit().putString(Keys.QUALITY_PREF, quality.name).commit()
        _preferencesFlow.value = readPreferencesSync()
    }

    suspend fun setLowLatencyEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(Keys.LOW_LATENCY, enabled).commit()
        _preferencesFlow.value = readPreferencesSync()
    }

    suspend fun setLivePreviewEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(Keys.LIVE_PREVIEW, enabled).commit()
        _preferencesFlow.value = readPreferencesSync()
    }

    suspend fun recordChannelWatch(stream: TwitchStream, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            val login = stream.userLogin.trim().lowercase()
            if (login.isBlank()) return@withContext
            val current = readWatchHistorySync().toMutableList()
            val idx = current.indexOfFirst { it.userLogin.equals(login, ignoreCase = true) }
            val updated = if (idx >= 0) {
                val prev = current.removeAt(idx)
                prev.copy(
                    userId = stream.userId.ifBlank { prev.userId },
                    displayName = stream.userName.ifBlank { prev.displayName },
                    avatarUrl = stream.avatarUrl.ifBlank { prev.avatarUrl },
                    watchCount = prev.watchCount + 1,
                    lastWatchedMs = nowMs,
                )
            } else {
                WatchedChannel(
                    userId = stream.userId,
                    userLogin = login,
                    displayName = stream.userName.ifBlank { login },
                    avatarUrl = stream.avatarUrl,
                    watchCount = 1,
                    lastWatchedMs = nowMs,
                )
            }
            current.add(0, updated)
            val trimmed = current
                .sortedWith(
                    compareByDescending<WatchedChannel> { it.pinned }
                        .thenByDescending { it.watchCount }
                        .thenByDescending { it.lastWatchedMs }
                )
                .take(50)
            prefs.edit().putString(Keys.WATCH_HISTORY, json.encodeToString(trimmed)).commit()
            _watchHistoryFlow.value = trimmed
        }

    suspend fun togglePinChannel(stream: TwitchStream, nowMs: Long = System.currentTimeMillis()): Boolean =
        withContext(Dispatchers.IO) {
            val login = stream.userLogin.trim().lowercase()
            if (login.isBlank()) return@withContext false
            val current = readWatchHistorySync().toMutableList()
            val idx = current.indexOfFirst { it.userLogin.equals(login, ignoreCase = true) }
            val nowPinned: Boolean
            val updated = if (idx >= 0) {
                val prev = current.removeAt(idx)
                nowPinned = !prev.pinned
                prev.copy(
                    userId = stream.userId.ifBlank { prev.userId },
                    displayName = stream.userName.ifBlank { prev.displayName },
                    avatarUrl = stream.avatarUrl.ifBlank { prev.avatarUrl },
                    pinned = nowPinned,
                    lastWatchedMs = nowMs,
                )
            } else {
                nowPinned = true
                WatchedChannel(
                    userId = stream.userId,
                    userLogin = login,
                    displayName = stream.userName.ifBlank { login },
                    avatarUrl = stream.avatarUrl,
                    watchCount = 1,
                    lastWatchedMs = nowMs,
                    pinned = true,
                )
            }
            current.add(0, updated)
            val trimmed = current
                .sortedWith(
                    compareByDescending<WatchedChannel> { it.pinned }
                        .thenByDescending { it.watchCount }
                        .thenByDescending { it.lastWatchedMs }
                )
                .take(50)
            prefs.edit().putString(Keys.WATCH_HISTORY, json.encodeToString(trimmed)).commit()
            _watchHistoryFlow.value = trimmed
            nowPinned
        }

    private fun readSessionSync(): AuthSession? {
        val token = prefs.getString(Keys.ACCESS_TOKEN, null).orEmpty()
        val userId = prefs.getString(Keys.USER_ID, null).orEmpty()
        if (token.isBlank() || userId.isBlank()) return null
        return AuthSession(
            accessToken = token,
            refreshToken = prefs.getString(Keys.REFRESH_TOKEN, null).orEmpty(),
            expiresAtEpochMs = prefs.getLong(Keys.EXPIRES_AT, 0L),
            user = UserProfile(
                id = userId,
                login = prefs.getString(Keys.USER_LOGIN, null).orEmpty(),
                displayName = prefs.getString(Keys.USER_DISPLAY_NAME, null).orEmpty(),
                avatarUrl = prefs.getString(Keys.USER_AVATAR, null).orEmpty(),
            ),
        )
    }

    private fun readPreferencesSync(): PlayerPreferences {
        val raw = prefs.getString(Keys.QUALITY_PREF, null)
        val quality = raw?.let { name -> QualityPreference.entries.firstOrNull { it.name == name } }
            ?: QualityPreference.MAX_SOURCE
        val lowLatency = prefs.getBoolean(Keys.LOW_LATENCY, true)
        return PlayerPreferences(
            qualityPreference = quality,
            lowLatencyEnabled = lowLatency,
            livePreviewEnabled = prefs.getBoolean(Keys.LIVE_PREVIEW, true),
        )
    }

    private fun readWebAuthTokenSync(): String? =
        prefs.getString(Keys.WEB_AUTH_TOKEN, null)?.takeIf { it.isNotBlank() }

    private fun readWatchHistorySync(): List<WatchedChannel> {
        val raw = prefs.getString(Keys.WATCH_HISTORY, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<WatchedChannel>>(raw)
        }.getOrDefault(emptyList())
    }
}
