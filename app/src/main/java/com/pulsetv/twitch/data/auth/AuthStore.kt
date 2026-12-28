package com.pulsetv.twitch.data.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pulsetv.twitch.domain.model.AuthSession
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.QualityPreference
import com.pulsetv.twitch.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "pulsetv_store")

class AuthStore(private val context: Context) {

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val EXPIRES_AT = longPreferencesKey("expires_at_ms")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_LOGIN = stringPreferencesKey("user_login")
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val USER_AVATAR = stringPreferencesKey("user_avatar")
        val QUALITY_PREF = stringPreferencesKey("quality_pref")
        val LOW_LATENCY = booleanPreferencesKey("low_latency")
    }

    val sessionFlow: Flow<AuthSession?> = context.pulseDataStore.data.map { prefs ->
        val token = prefs[Keys.ACCESS_TOKEN].orEmpty()
        val userId = prefs[Keys.USER_ID].orEmpty()
        if (token.isBlank() || userId.isBlank()) {
            null
        } else {
            AuthSession(
                accessToken = token,
                refreshToken = prefs[Keys.REFRESH_TOKEN].orEmpty(),
                expiresAtEpochMs = prefs[Keys.EXPIRES_AT] ?: 0L,
                user = UserProfile(
                    id = userId,
                    login = prefs[Keys.USER_LOGIN].orEmpty(),
                    displayName = prefs[Keys.USER_DISPLAY_NAME].orEmpty(),
                    avatarUrl = prefs[Keys.USER_AVATAR].orEmpty(),
                ),
            )
        }
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.pulseDataStore.data.map { prefs ->
        val quality = prefs[Keys.QUALITY_PREF]
            ?.let { raw -> QualityPreference.entries.firstOrNull { it.name == raw } }
            ?: QualityPreference.AUTO
        val lowLatency = prefs[Keys.LOW_LATENCY] ?: true
        PlayerPreferences(
            qualityPreference = quality,
            lowLatencyEnabled = lowLatency,
        )
    }

    suspend fun currentSession(): AuthSession? = sessionFlow.first()

    suspend fun currentPreferences(): PlayerPreferences = preferencesFlow.first()

    suspend fun saveSession(session: AuthSession) {
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = session.accessToken
            prefs[Keys.REFRESH_TOKEN] = session.refreshToken
            prefs[Keys.EXPIRES_AT] = session.expiresAtEpochMs
            prefs[Keys.USER_ID] = session.user.id
            prefs[Keys.USER_LOGIN] = session.user.login
            prefs[Keys.USER_DISPLAY_NAME] = session.user.displayName
            prefs[Keys.USER_AVATAR] = session.user.avatarUrl
        }
    }

    suspend fun updateTokens(accessToken: String, refreshToken: String, expiresAtEpochMs: Long) {
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            if (refreshToken.isNotBlank()) {
                prefs[Keys.REFRESH_TOKEN] = refreshToken
            }
            prefs[Keys.EXPIRES_AT] = expiresAtEpochMs
        }
    }

    suspend fun clearSession() {
        context.pulseDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.EXPIRES_AT)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_LOGIN)
            prefs.remove(Keys.USER_DISPLAY_NAME)
            prefs.remove(Keys.USER_AVATAR)
        }
    }

    suspend fun setQualityPreference(quality: QualityPreference) {
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.QUALITY_PREF] = quality.name
        }
    }

    suspend fun setLowLatencyEnabled(enabled: Boolean) {
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.LOW_LATENCY] = enabled
        }
    }
}
