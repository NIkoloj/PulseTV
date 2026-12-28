package com.pulsetv.twitch.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HelixListResponse<T>(
    val data: List<T> = emptyList(),
)

@Serializable
data class HelixUserDto(
    val id: String,
    val login: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("profile_image_url") val profileImageUrl: String = "",
)

@Serializable
data class HelixStreamDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("user_login") val userLogin: String,
    @SerialName("user_name") val userName: String,
    @SerialName("game_id") val gameId: String = "",
    @SerialName("game_name") val gameName: String = "",
    val title: String = "",
    @SerialName("viewer_count") val viewerCount: Int = 0,
    @SerialName("started_at") val startedAt: String = "",
    @SerialName("thumbnail_url") val thumbnailUrl: String = "",
    val language: String = "",
)

@Serializable
data class HelixFollowedChannelDto(
    @SerialName("broadcaster_id") val broadcasterId: String,
    @SerialName("broadcaster_login") val broadcasterLogin: String,
    @SerialName("broadcaster_name") val broadcasterName: String,
)

@Serializable
data class HelixGameDto(
    val id: String,
    val name: String,
    @SerialName("box_art_url") val boxArtUrl: String = "",
)

@Serializable
data class HelixSearchChannelDto(
    val id: String,
    @SerialName("broadcaster_login") val broadcasterLogin: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("game_name") val gameName: String = "",
    val title: String = "",
    @SerialName("is_live") val isLive: Boolean = false,
    @SerialName("thumbnail_url") val thumbnailUrl: String = "",
)
