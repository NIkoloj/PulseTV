package com.pulsetv.twitch.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.components.CategoryCard
import com.pulsetv.twitch.ui.components.HeroShowcase
import com.pulsetv.twitch.ui.components.StreamCard
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.home.LoadingRowPlaceholder
import com.pulsetv.twitch.ui.home.MessageBannerCard
import com.pulsetv.twitch.ui.home.SectionHeader

@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    onStreamSelected: (TwitchStream) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 44.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        item(key = "browse_hero", contentType = "hero") {
            HeroShowcase(stream = state.heroStream)
        }

        if (state.isLoading && state.topGames.isEmpty()) {
            item(key = "browse_loading") {
                LoadingRowPlaceholder(title = "Загружаем популярные категории…")
            }
        } else if (state.error != null && state.streams.isEmpty()) {
            item(key = "browse_error") {
                MessageBannerCard(
                    title = "Не удалось загрузить Обзор",
                    subtitle = state.error.orEmpty(),
                    primaryLabel = "Повторить",
                    onPrimaryClick = { viewModel.refresh() },
                )
            }
        } else {
            if (state.topGames.isNotEmpty()) {
                item(key = "top_games", contentType = "category_row") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            SectionHeader(title = "Популярные категории")
                            if (state.selectedGame != null) {
                                TvActionButton(
                                    text = "Сбросить: ${state.selectedGame?.name}",
                                    icon = Icons.Rounded.Close,
                                    onClick = { viewModel.selectGame(null) },
                                )
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 52.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            items(
                                items = state.topGames,
                                key = { it.id },
                                contentType = { "category_card" },
                            ) { game ->
                                CategoryCard(
                                    game = game,
                                    selected = state.selectedGame?.id == game.id,
                                    onClick = { viewModel.selectGame(game) },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "top_streams", contentType = "stream_row") {
                val sectionTitle = state.selectedGame?.let { "Стримы · ${it.name}" }
                    ?: "Топ трансляции прямо сейчас"
                if (state.isStreamsLoading) {
                    LoadingRowPlaceholder(title = sectionTitle)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SectionHeader(title = sectionTitle, count = state.streams.size)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 52.dp),
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                        ) {
                            items(
                                items = state.streams,
                                key = { it.id },
                                contentType = { "stream_card" },
                            ) { stream ->
                                StreamCard(
                                    stream = stream,
                                    onClick = { onStreamSelected(stream) },
                                    onFocused = { viewModel.onStreamFocused(stream) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
