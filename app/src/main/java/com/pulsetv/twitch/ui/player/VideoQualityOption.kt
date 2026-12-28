package com.pulsetv.twitch.ui.player

import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.Tracks
import kotlin.math.roundToInt

@Immutable
data class VideoQualityOption(
    val id: String,
    val label: String,
    val height: Int,
    val frameRate: Int,
    val bitrate: Int,
    val groupIndex: Int,
    val trackIndex: Int,
    val isAuto: Boolean = false,
) {
    companion object {
        val Auto = VideoQualityOption(
            id = "auto",
            label = "Авто",
            height = 0,
            frameRate = 0,
            bitrate = 0,
            groupIndex = -1,
            trackIndex = -1,
            isAuto = true,
        )
    }
}

fun extractVideoQualityOptions(tracks: Tracks): List<VideoQualityOption> {
    val candidates = mutableListOf<VideoQualityOption>()
    tracks.groups.forEachIndexed { groupIndex, group ->
        if (group.type != C.TRACK_TYPE_VIDEO) return@forEachIndexed
        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSupported(trackIndex)) continue
            val format = group.getTrackFormat(trackIndex)
            val height = format.height
            if (height <= 0) continue
            val fps = if (format.frameRate > 0f) format.frameRate.roundToInt() else 30
            val label = if (fps >= 50) "${height}p${fps}" else "${height}p"
            candidates += VideoQualityOption(
                id = "${groupIndex}_${trackIndex}_${height}_${fps}",
                label = label,
                height = height,
                frameRate = fps,
                bitrate = format.bitrate,
                groupIndex = groupIndex,
                trackIndex = trackIndex,
            )
        }
    }

    val deduped = candidates
        .groupBy { it.label }
        .values
        .map { sameLabel -> sameLabel.maxBy { it.bitrate } }
        .sortedWith(compareByDescending<VideoQualityOption> { it.height }.thenByDescending { it.frameRate })

    return listOf(VideoQualityOption.Auto) + deduped
}
