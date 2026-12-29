package com.pulsetv.twitch.ui.player

import android.app.Activity
import android.view.KeyEvent as AndroidKeyEvent
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.components.LivePill
import com.pulsetv.twitch.ui.components.MetaChip
import com.pulsetv.twitch.ui.components.StreamCard
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.theme.PulseColors
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import kotlin.math.roundToInt

private enum class HudSubPanel { NONE, QUALITY, CHANNELS }

@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    httpClient: OkHttpClient,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val liveChannels by viewModel.liveFollowedStreams.collectAsStateWithLifecycle()
    val pinnedLogins by viewModel.pinnedLogins.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val isCurrentPinned = state.stream.userLogin.lowercase() in pinnedLogins

    var hudVisible by remember { mutableStateOf(true) }
    var subPanel by remember { mutableStateOf(HudSubPanel.NONE) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var qualityOptions by remember { mutableStateOf(listOf(VideoQualityOption.Auto)) }
    var selectedQuality by remember { mutableStateOf(VideoQualityOption.Auto) }
    var activeResolutionBadge by remember { mutableStateOf("") }

    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }

    val trackSelector = remember {
        DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setForceHighestSupportedBitrate(true)
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setExceedRendererCapabilitiesIfNecessary(false)
            )
        }
    }

    val exoPlayer = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 30_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 2_500,
            )
            .build()

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            }
    }

    // Apply default quality preference (including MAX_SOURCE highest-bitrate lock) when starting playback
    LaunchedEffect(preferences.qualityPreference) {
        val pref = preferences.qualityPreference
        val builder = trackSelector.buildUponParameters()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setForceHighestSupportedBitrate(pref.forceHighestBitrate)
            .setExceedRendererCapabilitiesIfNecessary(false)
        if (pref.maxHeight != null) {
            builder.setMaxVideoSize(Int.MAX_VALUE, pref.maxHeight)
        } else {
            builder.clearVideoSizeConstraints()
        }
        trackSelector.setParameters(builder)
        selectedQuality = VideoQualityOption.Auto
    }

    // Keep TV screen awake strictly during playback
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                qualityOptions = extractVideoQualityOptions(tracks)
                activeResolutionBadge = formatVideoTelemetry(exoPlayer.videoFormat)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val badge = formatVideoTelemetry(exoPlayer.videoFormat)
                if (badge.isNotBlank()) {
                    activeResolutionBadge = badge
                } else if (videoSize.height > 0) {
                    activeResolutionBadge = "${videoSize.height}p"
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                // Auto-recover when HLS live window shifts past current position (e.g. after a commercial break)
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    playbackError = null
                    isBuffering = true
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                    return
                }
                playbackError = "Ошибка воспроизведения: ${error.errorCodeName}"
                isBuffering = false
            }
        }

        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Prepare ExoPlayer whenever stream URL resolves
    LaunchedEffect(state.resolved?.hlsPlaylistUrl) {
        val resolved = state.resolved ?: return@LaunchedEffect
        playbackError = null
        isBuffering = true
        activeResolutionBadge = ""
        selectedQuality = VideoQualityOption.Auto

        val dataSourceFactory = OkHttpDataSource.Factory(httpClient)
            .setUserAgent("PulseTV-AndroidTV/1.0")

        val liveConfig = MediaItem.LiveConfiguration.Builder()
            .setTargetOffsetMs(if (resolved.lowLatencyEnabled) 2_500L else 6_000L)
            .setMinPlaybackSpeed(0.97f)
            .setMaxPlaybackSpeed(1.04f)
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(resolved.hlsPlaylistUrl)
            .setLiveConfiguration(liveConfig)
            .build()

        val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
            .setAllowChunklessPreparation(true)
            .createMediaSource(mediaItem)

        exoPlayer.setMediaSource(hlsSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Live-edge drift watchdog: auto-resync if commercial break or buffering stalls playback far behind live
    LaunchedEffect(isPlaying, state.resolved?.hlsPlaylistUrl) {
        if (!isPlaying || state.resolved == null) return@LaunchedEffect
        while (true) {
            delay(12_000L)
            if (exoPlayer.isPlaying && exoPlayer.isCurrentMediaItemLive) {
                val liveOffset = exoPlayer.currentLiveOffset
                if (liveOffset != C.TIME_UNSET && liveOffset > 25_000L) {
                    exoPlayer.seekToDefaultPosition()
                }
            }
        }
    }

    // Auto-hide HUD cleanly during playback
    LaunchedEffect(hudVisible, subPanel, lastInteractionMs, isPlaying) {
        if (hudVisible && isPlaying && subPanel == HudSubPanel.NONE) {
            delay(4_200L)
            hudVisible = false
        }
    }

    // Focus management when HUD toggles
    LaunchedEffect(hudVisible) {
        if (hudVisible) {
            runCatching { playPauseFocus.requestFocus() }
        } else {
            runCatching { rootFocus.requestFocus() }
        }
    }

    BackHandler {
        when {
            subPanel != HudSubPanel.NONE -> {
                subPanel = HudSubPanel.NONE
                lastInteractionMs = System.currentTimeMillis()
            }
            hudVisible -> {
                hudVisible = false
            }
            else -> onBack()
        }
    }

    fun applyQuality(option: VideoQualityOption) {
        selectedQuality = option
        val params = trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (option.isAuto) {
            params
                .clearVideoSizeConstraints()
                .setForceHighestSupportedBitrate(preferences.qualityPreference.forceHighestBitrate)
        } else {
            val group = exoPlayer.currentTracks.groups.getOrNull(option.groupIndex)
            if (group != null) {
                params
                    .clearVideoSizeConstraints()
                    .setForceHighestSupportedBitrate(false)
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            }
        }
        trackSelector.setParameters(params)
        subPanel = HudSubPanel.NONE
        lastInteractionMs = System.currentTimeMillis()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                lastInteractionMs = System.currentTimeMillis()
                val nativeCode = keyEvent.nativeKeyEvent.keyCode

                if (nativeCode == AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    hudVisible = true
                    return@onPreviewKeyEvent true
                }

                if (!hudVisible) {
                    when (nativeCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                            hudVisible = true
                            subPanel = if (liveChannels.size > 1) HudSubPanel.CHANNELS else HudSubPanel.NONE
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                        AndroidKeyEvent.KEYCODE_ENTER,
                        AndroidKeyEvent.KEYCODE_DPAD_UP,
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT,
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            hudVisible = true
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        // Hardware-accelerated SurfaceView (zero TextureView overhead on Android TV!)
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    keepScreenOn = true
                    exoPlayer.setVideoSurfaceView(this)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle loading pill when resolving or buffering
        if (state.isResolving || isBuffering) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(999.dp))
                    .background(PulseColors.GlassFill)
                    .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = if (state.isResolving) "Подключаемся к ${state.stream.userName}…" else "Буферизация…",
                    color = PulseColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        // Error overlay if stream offline / unreachable
        val displayError = state.error ?: playbackError
        if (displayError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD907080C)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(PulseColors.Surface)
                        .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(24.dp))
                        .padding(36.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = state.stream.userName,
                        color = PulseColors.TextPrimary,
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = displayError,
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvActionButton(
                            text = "Повторить",
                            icon = Icons.Rounded.Refresh,
                            primary = true,
                            onClick = {
                                playbackError = null
                                viewModel.reload()
                            },
                        )
                        TvActionButton(
                            text = "Назад",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = onBack,
                        )
                    }
                }
            }
        }

        // Minimalist Apple TV / Netflix HUD
        AnimatedVisibility(
            visible = hudVisible && displayError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Info Gradient Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xD905060A), Color.Transparent),
                            )
                        )
                        .padding(horizontal = 48.dp, vertical = 30.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (state.stream.avatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = state.stream.avatarUrl,
                                contentDescription = state.stream.userName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(PulseColors.SurfaceElevated),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = state.stream.userName,
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                LivePill(viewerCount = state.stream.viewerCount)
                                if (activeResolutionBadge.isNotBlank()) {
                                    MetaChip(text = activeResolutionBadge)
                                }
                            }
                            if (state.stream.title.isNotBlank()) {
                                Text(
                                    text = state.stream.title,
                                    color = PulseColors.TextPrimary.copy(alpha = 0.82f),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (state.stream.gameName.isNotBlank()) {
                        MetaChip(
                            text = state.stream.gameName,
                            backgroundColor = PulseColors.GlassFill,
                        )
                    }
                }

                // Bottom Control Dock + Subpanels
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xE605060A)),
                            )
                        )
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // Quality Picker Subpanel
                    if (subPanel == HudSubPanel.QUALITY) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Качество трансляции",
                                color = PulseColors.TextSecondary,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(qualityOptions, key = { it.id }) { option ->
                                    QualityChip(
                                        label = option.label,
                                        selected = option.id == selectedQuality.id,
                                        onClick = { applyQuality(option) },
                                    )
                                }
                            }
                        }
                    }

                    // Quick Live Channel Switcher Subpanel
                    if (subPanel == HudSubPanel.CHANNELS && liveChannels.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Быстрое переключение · Ваши каналы в эфире",
                                color = PulseColors.TextSecondary,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                items(liveChannels, key = { it.userId }) { channel ->
                                    StreamCard(
                                        stream = channel,
                                        cardWidth = 212.dp,
                                        compact = true,
                                        onClick = {
                                            subPanel = HudSubPanel.NONE
                                            viewModel.switchToStream(channel)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Primary Player Action Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TvActionButton(
                            text = if (isPlaying) "Пауза" else "Смотреть",
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                lastInteractionMs = System.currentTimeMillis()
                            },
                            modifier = Modifier.focusRequester(playPauseFocus),
                        )

                        TvActionButton(
                            text = "В прямой эфир",
                            icon = Icons.Rounded.FastForward,
                            onClick = {
                                exoPlayer.seekToDefaultPosition()
                                if (!exoPlayer.isPlaying) exoPlayer.play()
                                lastInteractionMs = System.currentTimeMillis()
                            },
                        )

                        TvActionButton(
                            text = "Качество: ${selectedQuality.label}",
                            icon = Icons.Rounded.HighQuality,
                            onClick = {
                                subPanel = if (subPanel == HudSubPanel.QUALITY) HudSubPanel.NONE else HudSubPanel.QUALITY
                                lastInteractionMs = System.currentTimeMillis()
                            },
                        )

                        if (liveChannels.isNotEmpty()) {
                            TvActionButton(
                                text = "Каналы (${liveChannels.size})",
                                icon = Icons.Rounded.LiveTv,
                                onClick = {
                                    subPanel = if (subPanel == HudSubPanel.CHANNELS) HudSubPanel.NONE else HudSubPanel.CHANNELS
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                            )
                        }

                        TvActionButton(
                            text = if (isCurrentPinned) "★ Закреплён" else "Закрепить",
                            icon = Icons.Rounded.PushPin,
                            onClick = {
                                viewModel.togglePinCurrentStream()
                                lastInteractionMs = System.currentTimeMillis()
                            },
                        )

                        TvActionButton(
                            text = "Обновить",
                            icon = Icons.Rounded.Refresh,
                            onClick = {
                                viewModel.reload()
                                lastInteractionMs = System.currentTimeMillis()
                            },
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        TvActionButton(
                            text = "Назад",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = onBack,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val pillShape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = pillShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color(0x3DFFFFFF) else PulseColors.GlassFill,
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (selected) Color.White.copy(alpha = 0.65f) else PulseColors.GlassBorder),
                shape = pillShape,
            ),
            focusedBorder = Border.None,
        ),
    ) {
        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

private fun formatVideoTelemetry(format: androidx.media3.common.Format?): String {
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
    return listOf(res, codec, bitrate).filter { it.isNotBlank() }.joinToString(" · ")
}
