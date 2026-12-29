package com.pulsetv.twitch.ui.stage

import android.content.Context
import android.view.SurfaceView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.player.VideoQualityOption
import com.pulsetv.twitch.ui.player.extractVideoQualityOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import kotlin.math.roundToInt

/**
 * The one and only video player of the app. It lives behind the whole UI, so the stream the user is
 * looking at in the shelf is the very same stream that keeps playing when the UI dissolves.
 *
 * - browsing: focused stream plays muted, capped at 720p, after a short dwell;
 * - watching: sound on, user's quality preference applied, no reload if it is already playing.
 *
 * Previews are never written to watch history: history drives recommendations and "my channels".
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Stable
class StagePlayer(
    context: Context,
    private val httpClient: OkHttpClient,
    private val repository: TwitchRepository,
    private val scope: CoroutineScope,
) {
    private enum class Phase { IDLE, WAITING, LOADING, LOADED, FAILED }

    private var phase = Phase.IDLE
    private var loadJob: Job? = null
    private var recordJob: Job? = null
    private var suspended = false
    private var preferences = PlayerPreferences()

    var stream by mutableStateOf<TwitchStream?>(null)
        private set
    var watching by mutableStateOf(false)
        private set
    /** True once real video of [stream] is on screen; until then its still image covers the surface. */
    var frameVisible by mutableStateOf(false)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var behindLive by mutableStateOf(false)
        private set
    var qualityOptions by mutableStateOf(listOf(VideoQualityOption.Auto))
        private set
    var selectedQuality by mutableStateOf(VideoQualityOption.Auto)
        private set
    var telemetry by mutableStateOf("")
        private set

    private val trackSelector = DefaultTrackSelector(context).apply {
        setParameters(
            buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setExceedRendererCapabilitiesIfNecessary(false)
        )
    }

    private val exo: ExoPlayer = ExoPlayer.Builder(context)
        .setTrackSelector(trackSelector)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 15_000,
                    /* maxBufferMs = */ 30_000,
                    /* bufferForPlaybackMs = */ 1_500,
                    /* bufferForPlaybackAfterRebufferMs = */ 2_500,
                )
                .build()
        )
        .build()
        .apply {
            volume = 0f
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
        }

    init {
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (phase == Phase.LOADED) isLoading = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) error = null
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onRenderedFirstFrame() {
                if (phase == Phase.LOADED) frameVisible = true
            }

            override fun onTracksChanged(tracks: Tracks) {
                qualityOptions = extractVideoQualityOptions(tracks)
                telemetry = formatVideoTelemetry(exo.videoFormat)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                telemetry = formatVideoTelemetry(exo.videoFormat)
                    .ifBlank { if (videoSize.height > 0) "${videoSize.height}p" else "" }
            }

            override fun onPlayerError(playbackError: PlaybackException) {
                // Live window moved past us (e.g. after a commercial break): jump back to the edge
                if (playbackError.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    exo.seekToDefaultPosition()
                    exo.prepare()
                    exo.play()
                    return
                }
                fail("Эфир прервался (${playbackError.errorCodeName})")
            }
        })

        // Live-edge watchdog, same thresholds as before
        scope.launch {
            var tick = 0
            while (true) {
                delay(1_000L)
                val offset = if (phase == Phase.LOADED && exo.isCurrentMediaItemLive) {
                    exo.currentLiveOffset
                } else {
                    C.TIME_UNSET
                }
                behindLive = offset != C.TIME_UNSET && offset > 20_000L
                if (++tick % 12 == 0 && exo.isPlaying && offset != C.TIME_UNSET && offset > 25_000L) {
                    exo.seekToDefaultPosition()
                }
            }
        }
    }

    fun attach(view: SurfaceView) = exo.setVideoSurfaceView(view)

    fun updatePreferences(value: PlayerPreferences) {
        if (value == preferences) return
        val previewChanged = value.livePreviewEnabled != preferences.livePreviewEnabled
        val qualityChanged = value.qualityPreference != preferences.qualityPreference
        preferences = value
        if (watching) {
            if (qualityChanged) applyMode()
        } else if (previewChanged) {
            val current = stream
            clear()
            preview(current)
        }
    }

    /** Shows [target] behind the shelves. Rapid scrolling never hits the network thanks to the dwell. */
    fun preview(target: TwitchStream?) {
        if (watching) return
        if (target == null) {
            clear()
            return
        }
        if (isCurrent(target) && phase != Phase.IDLE) return
        clear()
        stream = target
        if (preferences.livePreviewEnabled && !suspended) load(target, PREVIEW_DWELL_MS)
    }

    /**
     * Opens [target] with sound. [viaZap] means the user is flipping through channels with ←/→:
     * the channel counts as watched only after they actually stay on it.
     */
    fun watch(target: TwitchStream, viaZap: Boolean = false) {
        watching = true
        val alreadyThere = isCurrent(target) && (phase == Phase.LOADED || phase == Phase.LOADING)
        if (!alreadyThere) {
            clear()
            stream = target
            load(target, if (viaZap) ZAP_DWELL_MS else 0L)
        }
        applyMode()
        recordJob?.cancel()
        recordJob = scope.launch {
            if (viaZap) delay(ZAP_RECORD_MS)
            runCatching { repository.recordChannelWatch(target) }
        }
    }

    /** Back to the shelves: the picture stays, only the sound goes. */
    fun leave() {
        watching = false
        recordJob?.cancel()
        if (!preferences.livePreviewEnabled || phase == Phase.FAILED) {
            val current = stream
            clear()
            stream = current
        } else {
            applyMode()
        }
    }

    fun reload() {
        val current = stream ?: return
        clear()
        stream = current
        load(current, 0L)
        applyMode()
    }

    fun togglePause() {
        if (exo.playWhenReady) exo.pause() else exo.play()
    }

    fun goLive() {
        exo.seekToDefaultPosition()
        exo.play()
    }

    fun selectQuality(option: VideoQualityOption) {
        selectedQuality = option
        val params = trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (option.isAuto) {
            params
                .clearVideoSizeConstraints()
                .setForceHighestSupportedBitrate(preferences.qualityPreference.forceHighestBitrate)
        } else {
            val group = exo.currentTracks.groups.getOrNull(option.groupIndex)
            if (group != null) {
                params
                    .clearVideoSizeConstraints()
                    .setForceHighestSupportedBitrate(false)
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            }
        }
        trackSelector.setParameters(params)
    }

    /** App went to background: free the decoder and the network. */
    fun suspend() {
        suspended = true
        val current = stream
        clear()
        stream = current
    }

    fun resume() {
        if (!suspended) return
        suspended = false
        val current = stream ?: return
        if (watching) reload() else preview(current)
    }

    fun release() {
        loadJob?.cancel()
        exo.release()
    }

    private fun isCurrent(target: TwitchStream) =
        stream?.userLogin.equals(target.userLogin, ignoreCase = true)

    private fun clear() {
        loadJob?.cancel()
        phase = Phase.IDLE
        stream = null
        frameVisible = false
        isLoading = false
        behindLive = false
        error = null
        telemetry = ""
        qualityOptions = listOf(VideoQualityOption.Auto)
        selectedQuality = VideoQualityOption.Auto
        exo.stop()
        exo.clearMediaItems()
    }

    private fun fail(message: String) {
        phase = Phase.FAILED
        isLoading = false
        frameVisible = false
        error = message
    }

    private fun applyMode() {
        selectedQuality = VideoQualityOption.Auto
        val params = trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (watching) {
            val quality = preferences.qualityPreference
            params.setForceHighestSupportedBitrate(quality.forceHighestBitrate)
            if (quality.maxHeight != null) {
                params.setMaxVideoSize(Int.MAX_VALUE, quality.maxHeight)
            } else {
                params.clearVideoSizeConstraints()
            }
        } else {
            params
                .setForceHighestSupportedBitrate(false)
                .setMaxVideoSize(Int.MAX_VALUE, PREVIEW_MAX_HEIGHT)
        }
        trackSelector.setParameters(params)
        exo.volume = if (watching) 1f else 0f
        exo.playWhenReady = true
    }

    private fun load(target: TwitchStream, dwellMs: Long) {
        phase = if (dwellMs > 0L) Phase.WAITING else Phase.LOADING
        isLoading = true
        loadJob = scope.launch {
            delay(dwellMs)
            phase = Phase.LOADING
            val resolved = try {
                repository.resolveLiveStream(target.userLogin)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                fail(e.message ?: "Не удалось загрузить видеопоток")
                return@launch
            }

            val mediaItem = MediaItem.Builder()
                .setUri(resolved.hlsPlaylistUrl)
                .setLiveConfiguration(
                    MediaItem.LiveConfiguration.Builder()
                        .setTargetOffsetMs(if (resolved.lowLatencyEnabled) 2_500L else 6_000L)
                        .setMinPlaybackSpeed(0.97f)
                        .setMaxPlaybackSpeed(1.04f)
                        .build()
                )
                .build()
            val dataSource = OkHttpDataSource.Factory(httpClient).setUserAgent("PulseTV-AndroidTV/1.0")

            applyMode()
            phase = Phase.LOADED
            exo.setMediaSource(
                HlsMediaSource.Factory(dataSource)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(mediaItem)
            )
            exo.prepare()
        }
    }

    private companion object {
        const val PREVIEW_DWELL_MS = 900L
        const val PREVIEW_MAX_HEIGHT = 720
        const val ZAP_DWELL_MS = 350L
        const val ZAP_RECORD_MS = 20_000L
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun formatVideoTelemetry(format: Format?): String {
    if (format == null || format.height <= 0) return ""
    val fps = if (format.frameRate > 0f) format.frameRate.roundToInt() else 0
    val res = if (fps >= 50) "${format.height}p$fps" else "${format.height}p"
    val codec = when {
        format.sampleMimeType?.contains("av01", ignoreCase = true) == true -> "AV1"
        format.sampleMimeType?.contains("hevc", ignoreCase = true) == true ||
            format.codecs?.startsWith("hev", ignoreCase = true) == true ||
            format.codecs?.startsWith("hvc", ignoreCase = true) == true -> "HEVC"
        format.sampleMimeType?.contains("avc", ignoreCase = true) == true -> "H.264"
        else -> ""
    }
    val bitrate = if (format.bitrate > 0) {
        String.format(java.util.Locale.US, "%.1f Mbps", format.bitrate / 1_000_000f)
    } else {
        ""
    }
    return listOf(res, codec, bitrate).filter { it.isNotBlank() }.joinToString(", ")
}
