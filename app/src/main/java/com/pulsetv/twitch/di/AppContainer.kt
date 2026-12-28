package com.pulsetv.twitch.di

import android.content.Context
import com.pulsetv.twitch.BuildConfig
import com.pulsetv.twitch.data.api.TwitchApiClient
import com.pulsetv.twitch.data.auth.AuthStore
import com.pulsetv.twitch.data.auth.TwitchAuthService
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.data.stream.HardwareCodecDetector
import com.pulsetv.twitch.data.stream.TwitchStreamResolver
import com.pulsetv.twitch.data.update.AppUpdater
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val authStore: AuthStore = AuthStore(
        context = context.applicationContext,
        json = json,
    )

    val authService: TwitchAuthService = TwitchAuthService(
        httpClient = httpClient,
        json = json,
    )

    val apiClient: TwitchApiClient = TwitchApiClient(
        httpClient = httpClient,
        json = json,
        clientId = BuildConfig.TWITCH_CLIENT_ID,
    )

    val streamResolver: TwitchStreamResolver = TwitchStreamResolver(
        httpClient = httpClient,
        json = json,
        supportedCodecsProvider = HardwareCodecDetector::detectSupportedTwitchCodecs,
    )

    val repository: TwitchRepository = TwitchRepository(
        clientId = BuildConfig.TWITCH_CLIENT_ID,
        authStore = authStore,
        authService = authService,
        apiClient = apiClient,
        streamResolver = streamResolver,
    )

    val appUpdater: AppUpdater = AppUpdater(
        httpClient = httpClient,
        json = json,
        githubRepo = BuildConfig.GITHUB_REPO,
        currentVersion = BuildConfig.VERSION_NAME,
    )
}
