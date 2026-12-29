package com.pulsetv.twitch.ui.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.pulsetv.twitch.domain.model.FollowedChannel
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.StageRequest
import com.pulsetv.twitch.ui.components.ChannelTile
import com.pulsetv.twitch.ui.components.NoticePill
import com.pulsetv.twitch.ui.components.ScreenGutter
import com.pulsetv.twitch.ui.components.StreamTile
import com.pulsetv.twitch.ui.components.TileSize
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    active: Boolean,
    contentFocusRequester: FocusRequester,
    navFocusRequester: FocusRequester,
    onStage: (StageRequest) -> Unit,
    onTopShelf: (Boolean) -> Unit,
    onStreamSelected: (TwitchStream) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    var fieldFocused by remember { mutableStateOf(false) }

    LaunchedEffect(active) {
        if (active) {
            onStage(StageRequest(stream = null, dim = true, keepPicture = true))
            onTopShelf(true)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(top = 96.dp)) {
            Box(Modifier.fillMaxWidth().padding(horizontal = ScreenGutter)) {
                if (state.query.isEmpty()) {
                    Text(
                        text = "Кого ищем?",
                        color = Color.White.copy(alpha = if (fieldFocused) 0.5f else 0.32f),
                        style = MaterialTheme.typography.displayLarge,
                    )
                }
                BasicTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChanged,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.displayLarge.copy(color = Color.White),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(contentFocusRequester)
                        .focusProperties { up = navFocusRequester }
                        .onFocusChanged { fieldFocused = it.isFocused },
                )
            }
            // Focus mark: the field has no box, so the line under it carries the state
            Box(
                Modifier
                    .padding(horizontal = ScreenGutter, vertical = 8.dp)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Color.White.copy(alpha = if (fieldFocused) 1f else 0.2f)),
            )

            val live = state.results.filter { it.isLive }
            val offline = state.results.filterNot { it.isLive }
            when {
                state.error != null -> Hint(state.error.orEmpty())
                state.query.trim().length < 2 -> Hint("Введите имя канала, хотя бы две буквы")
                state.results.isEmpty() && state.isSearching -> Hint("Ищем…")
                state.results.isEmpty() -> Hint("По запросу «${state.query}» ничего не нашлось")
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(TileSize.StreamWidth),
                    contentPadding = PaddingValues(start = ScreenGutter, end = ScreenGutter, top = 14.dp, bottom = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(TileSize.Gap),
                    verticalArrangement = Arrangement.spacedBy(TileSize.Gap),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(live, key = { it.id }) { channel ->
                        val stream = remember(channel) { channel.toPlayableStream() }
                        StreamTile(stream = stream, onClick = { onStreamSelected(stream) })
                    }
                    if (offline.isNotEmpty()) {
                        item(key = "offline_title", span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = "Не в эфире",
                                color = PulseColors.TextSecondary,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                        items(offline, key = { it.id }) { channel ->
                            ChannelTile(
                                channel = FollowedChannel(
                                    broadcasterId = channel.id,
                                    broadcasterLogin = channel.broadcasterLogin,
                                    broadcasterName = channel.displayName,
                                    avatarUrl = channel.avatarUrl,
                                ),
                                onClick = { viewModel.showOfflineNotice(channel.displayName) },
                                onFocused = {},
                            )
                        }
                    }
                }
            }
        }

        state.notice?.let { NoticePill(it, Modifier.align(Alignment.BottomCenter)) }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.7f),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 12.dp),
    )
}
