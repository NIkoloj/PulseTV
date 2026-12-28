package com.pulsetv.twitch.data.stream

import android.media.MediaCodecList
import android.os.Build

object HardwareCodecDetector {

    /**
     * Detects video codecs supported by hardware decoders on this Android TV device
     * so Twitch Usher serves the highest quality (including 1440p60/4K HEVC/AV1)
     * without offering streams the TV cannot smoothly decode.
     */
    fun detectSupportedTwitchCodecs(): String {
        val supported = mutableListOf<String>()
        val codecInfos = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        }.getOrDefault(emptyArray())

        fun hasHardwareDecoder(mime: String): Boolean = codecInfos.any { info ->
            if (info.isEncoder) return@any false
            val matchesMime = info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
            if (!matchesMime) return@any false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                val lower = info.name.lowercase()
                !lower.startsWith("omx.google.") && !lower.startsWith("c2.android.")
            }
        }

        if (hasHardwareDecoder("video/av01")) supported += "av1"
        if (hasHardwareDecoder("video/hevc")) supported += "h265"
        // H.264 (AVC) is universally supported on all Android TV devices
        supported += "h264"

        return supported.distinct().joinToString(",")
    }
}
