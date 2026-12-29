package com.pulsetv.twitch.ui.player

import android.app.Activity
import android.view.KeyEvent as AndroidKeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.components.ScreenGutter
import com.pulsetv.twitch.ui.components.StageCaption
import com.pulsetv.twitch.ui.components.StageCaptionView
import com.pulsetv.twitch.ui.components.StreamTile
import com.pulsetv.twitch.ui.components.TileSize
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.stage.StagePlayer
import com.pulsetv.twitch.ui.theme.PulseColors
import kotlinx.coroutines.delay

private enum class Panel { CONTROLS, QUALITY, CHANNELS }

/**
 * Everything that may appear over a stream being watched, which is normally nothing.
 * OK: controls. ←/→: previous/next of my channels. ↓: my channels. Back: hide, then leave.
 */
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    player: StagePlayer,
    onBack: () -> Unit,
) {
    val channels by viewModel.liveChannels.collectAsStateWithLifecycle()
    val pinnedLogins by viewModel.pinnedLogins.collectAsStateWithLifecycle()
    val stream = player.stream ?: return
    val pinned = stream.userLogin.lowercase() in pinnedLogins
    val others = remember(channels, stream.userLogin) {
        channels.filterNot { it.userLogin.equals(stream.userLogin, ignoreCase = true) }
    }

    var panel by remember { mutableStateOf<Panel?>(null) }
    var titleVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var slow by remember { mutableStateOf(false) }

    val rootFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    val error = player.error

    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // The name shows itself for a moment on every channel change
    LaunchedEffect(stream.userLogin) {
        titleVisible = true
        delay(3_000L)
        titleVisible = false
    }
    LaunchedEffect(panel, interaction, player.isPlaying) {
        if (panel == Panel.CONTROLS && player.isPlaying) {
            delay(3_500L)
            panel = null
        }
    }
    LaunchedEffect(player.isLoading, stream.userLogin) {
        slow = false
        if (player.isLoading) {
            delay(2_500L)
            slow = true
        }
    }
    LaunchedEffect(panel, error != null) {
        if (panel == null && error == null) {
            runCatching { rootFocus.requestFocus() }
        } else {
            // The panel has to be laid out before it can take focus
            repeat(5) {
                delay(30L)
                if (runCatching { panelFocus.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            }
        }
    }

    fun zap(step: Int) {
        val target = neighbourChannel(channels, stream, step)
        if (target != null) player.watch(target, viaZap = true) else panel = Panel.CONTROLS
    }

    BackHandler {
        when (panel) {
            Panel.QUALITY -> panel = Panel.CONTROLS
            Panel.CONTROLS, Panel.CHANNELS -> panel = null
            null -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(rootFocus)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                interaction++
                val code = event.nativeKeyEvent.keyCode
                when (code) {
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY,
                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        player.togglePause()
                        panel = Panel.CONTROLS
                        return@onPreviewKeyEvent true
                    }
                    AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                        zap(1)
                        return@onPreviewKeyEvent true
                    }
                    AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        zap(-1)
                        return@onPreviewKeyEvent true
                    }
                }
                val down = code == AndroidKeyEvent.KEYCODE_DPAD_DOWN
                when {
                    error != null -> when (code) {
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN, AndroidKeyEvent.KEYCODE_DPAD_UP -> true
                        else -> false
                    }
                    panel == Panel.CONTROLS && down -> {
                        if (others.isNotEmpty()) panel = Panel.CHANNELS
                        true
                    }
                    panel == Panel.CHANNELS && code == AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        panel = Panel.CONTROLS
                        true
                    }
                    panel != null -> false
                    else -> when (code) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> { zap(-1); true }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> { zap(1); true }
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                            panel = if (others.isNotEmpty()) Panel.CHANNELS else Panel.CONTROLS
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                        AndroidKeyEvent.KEYCODE_ENTER,
                        AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                            panel = Panel.CONTROLS
                            true
                        }
                        else -> false
                    }
                }
            }
            .focusable(),
    ) {
        AnimatedVisibility(
            visible = titleVisible || panel != null || error != null || slow,
            enter = fadeIn(tween(250)) + slideInVertically(tween(420)) { it / 16 },
            exit = fadeOut(tween(420)) + slideOutVertically(tween(420)) { it / 16 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black.copy(alpha = 0.88f),
                        )
                    )
                    .padding(top = 110.dp, bottom = 32.dp)
                    // Focus never leaks into the shelves that wait underneath
                    .focusProperties { onExit = { if (panel != null || player.error != null) cancelFocusChange() } }
                    .focusGroup(),
            ) {
                StageCaptionView(
                    StageCaption(
                        key = stream.userId.ifBlank { stream.userLogin },
                        name = stream.userName,
                        title = error ?: stream.title,
                        meta = if (error == null && slow) "Подключаемся…" else "",
                    )
                )
                when {
                    error != null -> Row(
                        modifier = Modifier.padding(horizontal = ScreenGutter).padding(top = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TvActionButton(
                            text = "Повторить",
                            primary = true,
                            onClick = { player.reload() },
                            modifier = Modifier.focusRequester(panelFocus),
                        )
                        TvActionButton(text = "Назад", onClick = onBack)
                    }

                    panel == Panel.CONTROLS -> Controls(
                        player = player,
                        pinned = pinned,
                        firstFocus = panelFocus,
                        onQuality = { panel = Panel.QUALITY },
                        onPin = { viewModel.togglePin(stream) },
                    )

                    panel == Panel.QUALITY -> LazyRow(
                        contentPadding = PaddingValues(horizontal = ScreenGutter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 18.dp),
                    ) {
                        items(player.qualityOptions, key = { it.id }) { option ->
                            val selected = option.id == player.selectedQuality.id
                            TvActionButton(
                                text = option.label,
                                icon = if (selected) Icons.Rounded.Check else null,
                                primary = selected,
                                onClick = {
                                    player.selectQuality(option)
                                    panel = Panel.CONTROLS
                                },
                                modifier = if (selected) Modifier.focusRequester(panelFocus) else Modifier,
                            )
                        }
                    }

                    panel == Panel.CHANNELS -> Channels(
                        channels = others,
                        firstFocus = panelFocus,
                        onSelect = {
                            panel = null
                            player.watch(it)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Controls(
    player: StagePlayer,
    pinned: Boolean,
    firstFocus: FocusRequester,
    onQuality: () -> Unit,
    onPin: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter).padding(top = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TvActionButton(
            text = null,
            icon = if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (player.isPlaying) "Пауза" else "Продолжить",
            primary = true,
            onClick = { player.togglePause() },
            modifier = Modifier.focusRequester(firstFocus),
        )
        TvActionButton(
            text = null,
            icon = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
            contentDescription = if (pinned) "Открепить канал" else "Закрепить канал",
            primary = pinned,
            onClick = onPin,
        )
        TvActionButton(
            text = if (player.selectedQuality.isAuto) "Качество" else player.selectedQuality.label,
            onClick = onQuality,
        )
        if (player.behindLive) {
            TvActionButton(text = "К прямому эфиру", onClick = { player.goLive() })
        }

        Spacer(Modifier.weight(1f))
        if (player.telemetry.isNotBlank()) {
            Text(
                text = player.telemetry,
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
            )
        }
        if (!player.behindLive) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(PulseColors.LiveCrimson))
            Text(text = "В эфире", color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Channels(
    channels: List<TwitchStream>,
    firstFocus: FocusRequester,
    onSelect: (TwitchStream) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = ScreenGutter, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(TileSize.Gap),
        modifier = Modifier.fillMaxWidth().height(TileSize.StreamHeight + 28.dp),
    ) {
        items(channels, key = { it.userId }) { channel ->
            StreamTile(
                stream = channel,
                onClick = { onSelect(channel) },
                modifier = if (channel == channels.first()) Modifier.focusRequester(firstFocus) else Modifier,
            )
        }
    }
}
