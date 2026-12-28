package com.pulsetv.twitch.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
data class UserProfile(
    val id: String,
    val login: String,
    val displayName: String,
    val avatarUrl: String,
)

@Immutable
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
    val user: UserProfile,
)

@Immutable
data class DeviceCodeInfo(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
)

@Immutable
data class TwitchStream(
    val id: String,
    val userId: String,
    val userLogin: String,
    val userName: String,
    val gameId: String,
    val gameName: String,
    val title: String,
    val viewerCount: Int,
    val startedAtIso: String,
    val thumbnailUrlTemplate: String,
    val avatarUrl: String = "",
) {
    fun cardThumbnailUrl(cacheBucket: Long = currentThumbnailBucket()): String =
        formatThumbnailUrl(thumbnailUrlTemplate, width = 480, height = 270, cacheBucket = cacheBucket)

    fun heroThumbnailUrl(cacheBucket: Long = currentThumbnailBucket()): String =
        formatThumbnailUrl(thumbnailUrlTemplate, width = 1280, height = 720, cacheBucket = cacheBucket)
}

@Immutable
data class FollowedChannel(
    val broadcasterId: String,
    val broadcasterLogin: String,
    val broadcasterName: String,
    val avatarUrl: String,
    val isLive: Boolean = false,
)

@Immutable
data class TwitchGame(
    val id: String,
    val name: String,
    val boxArtUrlTemplate: String,
) {
    fun boxArtUrl(width: Int = 285, height: Int = 380): String =
        boxArtUrlTemplate
            .replace("{width}", width.toString())
            .replace("{height}", height.toString())
}

@Immutable
data class SearchChannelResult(
    val id: String,
    val broadcasterLogin: String,
    val displayName: String,
    val gameName: String,
    val title: String,
    val isLive: Boolean,
    val avatarUrl: String,
) {
    fun toPlayableStream(): TwitchStream = TwitchStream(
        id = id,
        userId = id,
        userLogin = broadcasterLogin,
        userName = displayName,
        gameId = "",
        gameName = gameName,
        title = title,
        viewerCount = 0,
        startedAtIso = "",
        thumbnailUrlTemplate = "https://static-cdn.jtvnw.net/previews-ttv/live_user_${broadcasterLogin.lowercase()}-{width}x{height}.jpg",
        avatarUrl = avatarUrl,
    )
}

enum class QualityPreference(val label: String, val maxHeight: Int?) {
    AUTO("Авто (рекомендуется)", null),
    SOURCE_1080("1080p (макс.)", 1080),
    HD_720("720p HD", 720),
    SD_480("480p экономичный", 480),
}

@Immutable
data class PlayerPreferences(
    val qualityPreference: QualityPreference = QualityPreference.AUTO,
    val lowLatencyEnabled: Boolean = true,
)

@Immutable
data class ResolvedStream(
    val channelLogin: String,
    val hlsPlaylistUrl: String,
    val lowLatencyEnabled: Boolean,
)

@Immutable
@Serializable
data class WatchedChannel(
    val userId: String,
    val userLogin: String,
    val displayName: String,
    val avatarUrl: String = "",
    val watchCount: Int = 1,
    val lastWatchedMs: Long = 0L,
    val pinned: Boolean = false,
)

@Immutable
data class ChannelFeedItem(
    val stream: TwitchStream,
    val badge: String? = null,
)

fun currentThumbnailBucket(nowMs: Long = System.currentTimeMillis()): Long = nowMs / 120_000L

fun formatThumbnailUrl(
    template: String,
    width: Int,
    height: Int,
    cacheBucket: Long = currentThumbnailBucket(),
): String {
    if (template.isBlank()) return ""
    val sized = template
        .replace("{width}", width.toString())
        .replace("{height}", height.toString())
    val separator = if ('?' in sized) '&' else '?'
    return "$sized${separator}t=$cacheBucket"
}

fun formatViewerCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", count / 1_000_000f)
    count >= 10_000 -> String.format(java.util.Locale.US, "%.1fK", count / 1_000f)
    count >= 1_000 -> String.format(java.util.Locale.US, "%.1fK", count / 1_000f)
    else -> count.toString()
}

fun formatUptime(startedAtIso: String, nowMs: Long = System.currentTimeMillis()): String {
    if (startedAtIso.isBlank()) return ""
    return try {
        val startedMs = java.time.Instant.parse(startedAtIso).toEpochMilli()
        val diffSec = ((nowMs - startedMs) / 1000L).coerceAtLeast(0L)
        val hours = diffSec / 3600L
        val minutes = (diffSec % 3600L) / 60L
        when {
            hours > 0 -> "${hours}ч ${minutes}м"
            minutes > 0 -> "${minutes}м"
            else -> "только что"
        }
    } catch (_: Exception) {
        ""
    }
}
