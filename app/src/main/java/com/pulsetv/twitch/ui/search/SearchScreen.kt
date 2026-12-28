package com.pulsetv.twitch.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.SearchChannelResult
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.components.LivePill
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    contentFocusRequester: FocusRequester,
    navFocusRequester: FocusRequester,
    onStreamSelected: (TwitchStream) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    var searchFocused by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 78.dp, start = 48.dp, end = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Apple TV Glass Search Bar with explicit Up -> NavBar focus routing
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (searchFocused) PulseColors.SurfaceFocused else PulseColors.SurfaceElevated)
                        .border(
                            width = if (searchFocused) 2.dp else 1.dp,
                            color = if (searchFocused) PulseColors.FocusBorder else PulseColors.GlassBorder,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .padding(horizontal = 20.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (searchFocused) Color.White else PulseColors.TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.query.isEmpty()) {
                            Text(
                                text = "Поиск каналов Twitch…",
                                color = PulseColors.TextMuted,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        BasicTextField(
                            value = state.query,
                            onValueChange = viewModel::onQueryChanged,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(PulseColors.AccentSoft),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(contentFocusRequester)
                                .focusProperties { up = navFocusRequester }
                                .onFocusChanged { searchFocused = it.isFocused },
                        )
                    }
                }

                if (state.query.isNotEmpty()) {
                    TvActionButton(
                        text = "Очистить",
                        icon = Icons.Rounded.Close,
                        onClick = { viewModel.clearQuery() },
                        modifier = Modifier.focusProperties { up = navFocusRequester },
                    )
                }
            }

            when {
                state.isSearching -> {
                    Text(
                        text = "Ищем каналы…",
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                state.error != null -> {
                    Text(
                        text = state.error.orEmpty(),
                        color = PulseColors.LiveCrimson,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                state.query.trim().length < 2 -> {
                    Text(
                        text = "Введите минимум 2 символа — в начале списка появятся каналы, которые сейчас в эфире.",
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                state.results.isEmpty() -> {
                    Text(
                        text = "По запросу «${state.query}» ничего не найдено",
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            items = state.results,
                            key = { it.id },
                        ) { channel ->
                            SearchResultCard(
                                channel = channel,
                                onClick = {
                                    if (channel.isLive) {
                                        onStreamSelected(channel.toPlayableStream())
                                    } else {
                                        viewModel.showOfflineNotice(channel.displayName)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        state.notice?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(PulseColors.SurfaceFocused)
                    .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = msg,
                    color = PulseColors.TextPrimary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    channel: SearchChannelResult,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (focused) 2f else 0f)
            .onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PulseColors.Surface,
            focusedContainerColor = PulseColors.SurfaceFocused,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, PulseColors.GlassBorder), shape = shape),
            focusedBorder = Border(BorderStroke(2.dp, PulseColors.FocusBorder), shape = shape),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = channel.avatarUrl,
                contentDescription = channel.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(PulseColors.SurfaceElevated),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = channel.displayName,
                        color = if (focused) Color.White else PulseColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (channel.isLive) {
                        LivePill()
                    }
                }

                if (channel.title.isNotBlank()) {
                    Text(
                        text = channel.title,
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = when {
                        channel.gameName.isNotBlank() -> channel.gameName
                        channel.isLive -> "В эфире"
                        else -> "Оффлайн"
                    },
                    color = if (channel.isLive) PulseColors.AccentSoft else PulseColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
