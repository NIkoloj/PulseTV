package com.pulsetv.twitch.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.domain.model.formatOnAir
import com.pulsetv.twitch.ui.StageRequest
import com.pulsetv.twitch.ui.components.ChannelTile
import com.pulsetv.twitch.ui.components.NoticePill
import com.pulsetv.twitch.ui.components.ScreenGutter
import com.pulsetv.twitch.ui.components.Shelf
import com.pulsetv.twitch.ui.components.ShelfStack
import com.pulsetv.twitch.ui.components.StageCaption
import com.pulsetv.twitch.ui.components.StageCaptionView
import com.pulsetv.twitch.ui.components.StreamTile
import com.pulsetv.twitch.ui.components.TileSize
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.components.rememberShelfStackState
import kotlinx.coroutines.delay

/**
 * «Сейчас». Shelves and their order come straight from the repository rules:
 * pinned → followed → recently watched, then language- and game-matched recommendations, then offline.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    active: Boolean,
    mayTakeFocus: Boolean,
    contentFocusRequester: FocusRequester,
    navFocusRequester: FocusRequester,
    onStage: (StageRequest) -> Unit,
    onTopShelf: (Boolean) -> Unit,
    onStreamSelected: (TwitchStream) -> Unit,
    onNavigateToBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val shelfState = rememberShelfStackState(contentFocusRequester)
    var focusedKey by remember { mutableStateOf<String?>(null) }
    var openedUserId by remember { mutableStateOf<String?>(null) }

    // Quiet refresh while the user is just browsing
    LaunchedEffect(active) {
        while (active) {
            delay(90_000L)
            viewModel.refresh(silent = true)
        }
    }

    LaunchedEffect(state.stageStream, state.offlineFocus, active) {
        if (active) onStage(StageRequest(state.stageStream, dim = state.offlineFocus != null || state.stageStream == null))
    }

    // First load, and the rare case when the focused channel has just gone offline
    LaunchedEffect(state.myLiveChannels, state.recommendedStreams, state.offlineChannels, state.error, mayTakeFocus) {
        if (!active || !mayTakeFocus || state.isLoading) return@LaunchedEffect
        val keys = state.myLiveChannels.map { "my_${it.stream.userId}" } +
            state.recommendedStreams.map { "rec_${it.userId}" } +
            state.offlineChannels.map { "off_${it.broadcasterLogin}" }
        // A watched recommendation joins «my channels»: follow it to its new place
        val opened = openedUserId
        if (opened != null && "rec_$opened" !in keys && "my_$opened" in keys) {
            openedUserId = null
            delay(60L)
            shelfState.moveTo(0, "my_$opened")
        } else if (focusedKey !in keys && !shelfState.leftForNavigation) {
            delay(60L)
            if (state.hasLive) shelfState.moveTo(0) else runCatching { contentFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = active && shelfState.current > 0) {
        shelfState.moveTo(0)
    }

    val shelves = buildList {
        if (state.myLiveChannels.isNotEmpty()) {
            add(Shelf("my", "Мои каналы в эфире", TileSize.StreamHeight, state.myLiveChannels.map { "my_${it.stream.userId}" }) {
                itemsIndexed(state.myLiveChannels, key = { _, item -> "my_${item.stream.userId}" }) { _, item ->
                    StreamTile(
                        stream = item.stream,
                        modifier = shelfState.tile("my", "my_${item.stream.userId}"),
                        onClick = {
                            openedUserId = null
                            onStreamSelected(item.stream)
                        },
                        onLongClick = { viewModel.togglePin(item.stream) },
                        onFocused = {
                            focusedKey = "my_${item.stream.userId}"
                            viewModel.onStreamFocused(item.stream)
                        },
                    )
                }
            })
        }
        if (state.recommendedStreams.isNotEmpty()) {
            add(Shelf("recommended", "Похожие эфиры", TileSize.StreamHeight, state.recommendedStreams.map { "rec_${it.userId}" }) {
                itemsIndexed(state.recommendedStreams, key = { _, s -> "rec_${s.userId}" }) { _, stream ->
                    StreamTile(
                        stream = stream,
                        modifier = shelfState.tile("recommended", "rec_${stream.userId}"),
                        onClick = {
                            openedUserId = stream.userId
                            onStreamSelected(stream)
                        },
                        onLongClick = { viewModel.togglePin(stream) },
                        onFocused = {
                            focusedKey = "rec_${stream.userId}"
                            viewModel.onStreamFocused(stream)
                        },
                    )
                }
            })
        }
        if (state.offlineChannels.isNotEmpty() && (state.hasLive || state.error == null)) {
            add(Shelf("offline", "Не в эфире", TileSize.StreamHeight, state.offlineChannels.map { "off_${it.broadcasterLogin}" }) {
                itemsIndexed(state.offlineChannels, key = { _, ch -> "off_${ch.broadcasterLogin}" }) { _, channel ->
                    ChannelTile(
                        channel = channel,
                        modifier = shelfState.tile("offline", "off_${channel.broadcasterLogin}"),
                        onClick = { viewModel.onOfflineChannelClicked(channel) },
                        onFocused = {
                            focusedKey = "off_${channel.broadcasterLogin}"
                            viewModel.onOfflineFocused(channel)
                        },
                    )
                }
            })
        }
    }
    LaunchedEffect(shelfState.current, active) { if (active) onTopShelf(shelfState.current == 0) }

    val offline = state.offlineFocus
    val stream = state.stageStream
    val caption = when {
        offline != null -> StageCaption("off_${offline.broadcasterLogin}", offline.broadcasterName, "Сейчас не в эфире")
        stream != null -> {
            val reason = when (state.myLiveChannels.firstOrNull { it.stream.userId == stream.userId }?.badge) {
                "★ Закреплён" -> "закреплён"
                "Вы смотрели" -> "вы смотрели"
                else -> ""
            }
            StageCaption(
                key = stream.userId,
                name = stream.userName,
                title = stream.title.ifBlank { "Прямой эфир" },
                meta = listOf(stream.gameName, formatOnAir(stream.startedAtIso), reason)
                    .filter { it.isNotBlank() }.joinToString(", "),
            )
        }
        else -> null
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.isLoading && !state.hasLive -> Unit // black screen for a moment beats a skeleton

            state.error != null && !state.hasLive -> StageMessage(
                title = "Не удалось загрузить каналы",
                text = state.error.orEmpty(),
                action = "Повторить",
                onAction = { viewModel.refresh() },
                contentFocusRequester = contentFocusRequester,
                navFocusRequester = navFocusRequester,
                modifier = Modifier.align(Alignment.BottomStart),
            )

            !state.hasLive -> Column(modifier = Modifier.align(Alignment.BottomStart)) {
                StageMessage(
                    title = "Сейчас никто не в эфире",
                    text = "Загляните в категории. Каналы, которые вы посмотрите или закрепите, появятся здесь.",
                    action = "Открыть категории",
                    onAction = onNavigateToBrowse,
                    contentFocusRequester = contentFocusRequester,
                    navFocusRequester = navFocusRequester,
                )
            }

            else -> Column(modifier = Modifier.align(Alignment.BottomStart)) {
                StageCaptionView(caption)
                Spacer(Modifier.height(18.dp))
                ShelfStack(
                    shelves = shelves,
                    state = shelfState,
                    navFocusRequester = navFocusRequester,
                )
            }
        }

        state.statusNotice?.let { NoticePill(it, Modifier.align(Alignment.BottomCenter)) }
    }
}

@Composable
internal fun StageMessage(
    title: String,
    text: String,
    action: String,
    onAction: () -> Unit,
    contentFocusRequester: FocusRequester,
    navFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = 64.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = title, color = Color.White, style = MaterialTheme.typography.displayMedium)
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.widthIn(max = 560.dp),
        )
        Row(Modifier.padding(top = 10.dp)) {
            TvActionButton(
                text = action,
                primary = true,
                onClick = onAction,
                modifier = Modifier
                    .focusRequester(contentFocusRequester)
                    .focusProperties { up = navFocusRequester },
            )
        }
    }
}
