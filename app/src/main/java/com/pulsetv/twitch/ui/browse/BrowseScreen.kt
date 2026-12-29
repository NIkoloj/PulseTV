package com.pulsetv.twitch.ui.browse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.domain.model.formatOnAir
import com.pulsetv.twitch.ui.StageRequest
import com.pulsetv.twitch.ui.components.GameTile
import com.pulsetv.twitch.ui.components.ScreenGutter
import com.pulsetv.twitch.ui.components.Shelf
import com.pulsetv.twitch.ui.components.ShelfStack
import com.pulsetv.twitch.ui.components.StageCaption
import com.pulsetv.twitch.ui.components.StageCaptionView
import com.pulsetv.twitch.ui.components.StreamTile
import com.pulsetv.twitch.ui.components.TileSize
import com.pulsetv.twitch.ui.components.rememberShelfStackState
import com.pulsetv.twitch.ui.home.StageMessage

@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    active: Boolean,
    contentFocusRequester: FocusRequester,
    navFocusRequester: FocusRequester,
    onStage: (StageRequest) -> Unit,
    onTopShelf: (Boolean) -> Unit,
    onStreamSelected: (TwitchStream) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val shelfState = rememberShelfStackState(contentFocusRequester)
    var enterStreams by remember { mutableStateOf(false) }

    LaunchedEffect(state.stageStream, active) {
        if (active) onStage(StageRequest(state.stageStream, dim = state.stageStream == null))
    }
    LaunchedEffect(shelfState.current, active) { if (active) onTopShelf(shelfState.current == 0) }

    // OK on a poster steps into its streams, waiting for them if they are still loading
    LaunchedEffect(enterStreams, state.streams) {
        if (enterStreams && state.streams.isNotEmpty()) {
            enterStreams = false
            shelfState.moveTo(1)
        }
    }

    BackHandler(enabled = active && shelfState.current > 0) {
        shelfState.moveTo(0)
    }

    val shelves = buildList {
        add(Shelf("games", "Категории", TileSize.PosterHeight, listOf("all") + state.games.map { it.id }) {
            itemsIndexed(listOf(null) + state.games, key = { _, g -> g?.id ?: "all" }) { _, game ->
                GameTile(
                    game = game,
                    modifier = shelfState.tile("games", game?.id ?: "all"),
                    onClick = {
                        viewModel.onGameFocused(game)
                        enterStreams = true
                    },
                    onFocused = {
                        enterStreams = false
                        viewModel.onGameFocused(game)
                    },
                )
            }
        })
        if (state.streams.isNotEmpty()) {
            add(Shelf("streams", state.selectedGame?.name ?: "Все эфиры", TileSize.StreamHeight, state.streams.map { it.id }) {
                itemsIndexed(state.streams, key = { _, s -> s.id }) { _, stream ->
                    StreamTile(
                        stream = stream,
                        modifier = shelfState.tile("streams", stream.id),
                        onClick = { onStreamSelected(stream) },
                        onFocused = { viewModel.onStreamFocused(stream) },
                    )
                }
            })
        }
    }

    val stream = state.stageStream
    val caption = if (state.onPosters || stream == null) {
        val names = state.streams.take(3).joinToString(", ") { it.userName }
        StageCaption(
            key = "game_${state.selectedGame?.id}",
            name = state.selectedGame?.name ?: "Все эфиры",
            title = when {
                names.isNotBlank() -> "Сейчас в эфире $names"
                state.streamsLoading -> " "
                else -> "Сейчас никто не в эфире"
            },
        )
    } else {
        StageCaption(
            key = stream.userId,
            name = stream.userName,
            title = stream.title.ifBlank { "Прямой эфир" },
            meta = listOf(stream.gameName, formatOnAir(stream.startedAtIso))
                .filter { it.isNotBlank() }.joinToString(", "),
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.isLoading && state.games.isEmpty() -> Unit

            state.error != null && state.games.isEmpty() -> StageMessage(
                title = "Не удалось загрузить категории",
                text = state.error.orEmpty(),
                action = "Повторить",
                onAction = { viewModel.refresh() },
                contentFocusRequester = contentFocusRequester,
                navFocusRequester = navFocusRequester,
                modifier = Modifier.align(Alignment.BottomStart),
            )

            else -> Column(modifier = Modifier.align(Alignment.BottomStart)) {
                StageCaptionView(caption)
                Spacer(Modifier.height(16.dp))
                ShelfStack(
                    shelves = shelves,
                    state = shelfState,
                    navFocusRequester = navFocusRequester,
                    leading = ScreenGutter + TileSize.PosterWidth + TileSize.Gap,
                )
            }
        }
    }
}
