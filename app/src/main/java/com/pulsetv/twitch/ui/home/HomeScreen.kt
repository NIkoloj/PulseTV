package com.pulsetv.twitch.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.components.ChannelAvatarCard
import com.pulsetv.twitch.ui.components.HeroShowcase
import com.pulsetv.twitch.ui.components.StreamCard
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onStreamSelected: (TwitchStream) -> Unit,
    onNavigateToBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val firstCardFocus = remember { FocusRequester() }

    LaunchedEffect(state.liveStreams.firstOrNull()?.id) {
        if (state.liveStreams.isNotEmpty()) {
            runCatching { firstCardFocus.requestFocus() }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item(key = "hero", contentType = "hero") {
                HeroShowcase(stream = state.heroStream)
            }

            when {
                state.isLoading && state.liveStreams.isEmpty() -> {
                    item(key = "loading") {
                        LoadingRowPlaceholder(title = "Загружаем ваши каналы…")
                    }
                }

                state.error != null && state.liveStreams.isEmpty() -> {
                    item(key = "error") {
                        MessageBannerCard(
                            title = "Не удалось загрузить ленту",
                            subtitle = state.error.orEmpty(),
                            primaryLabel = "Повторить",
                            onPrimaryClick = { viewModel.refresh() },
                        )
                    }
                }

                state.liveStreams.isEmpty() -> {
                    item(key = "empty_live") {
                        MessageBannerCard(
                            title = "Сейчас никто из ваших каналов не в эфире",
                            subtitle = "Загляните в раздел «Обзор», чтобы посмотреть популярные трансляции прямо сейчас.",
                            primaryLabel = "Открыть Обзор",
                            onPrimaryClick = onNavigateToBrowse,
                            secondaryLabel = "Обновить",
                            onSecondaryClick = { viewModel.refresh() },
                        )
                    }
                }

                else -> {
                    item(key = "live_row", contentType = "stream_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SectionHeader(
                                title = "В эфире сейчас",
                                count = state.liveStreams.size,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 52.dp),
                                horizontalArrangement = Arrangement.spacedBy(22.dp),
                            ) {
                                items(
                                    items = state.liveStreams,
                                    key = { it.userId },
                                    contentType = { "stream_card" },
                                ) { stream ->
                                    val isFirst = stream.userId == state.liveStreams.firstOrNull()?.userId
                                    StreamCard(
                                        stream = stream,
                                        onClick = { onStreamSelected(stream) },
                                        onFocused = { viewModel.onStreamFocused(stream) },
                                        modifier = if (isFirst) Modifier.focusRequester(firstCardFocus) else Modifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.offlineChannels.isNotEmpty()) {
                item(key = "offline_row", contentType = "offline_row") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SectionHeader(
                            title = "Отслеживаемые оффлайн",
                            count = state.offlineChannels.size,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 52.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(
                                items = state.offlineChannels,
                                key = { it.broadcasterId },
                                contentType = { "offline_channel" },
                            ) { channel ->
                                ChannelAvatarCard(
                                    channel = channel,
                                    onClick = { viewModel.onOfflineChannelClicked(channel) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subtle Apple TV toast banner if user clicks an offline channel
        state.statusNotice?.let { notice ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(PulseColors.SurfaceFocused)
                    .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = notice,
                    color = PulseColors.TextPrimary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
internal fun SectionHeader(
    title: String,
    count: Int? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = PulseColors.TextPrimary,
            style = MaterialTheme.typography.headlineMedium,
        )
        if (count != null && count > 0) {
            Text(
                text = count.toString(),
                color = PulseColors.TextMuted,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
internal fun LoadingRowPlaceholder(title: String) {
    Column(
        modifier = Modifier.padding(horizontal = 52.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = title,
            color = PulseColors.TextSecondary,
            style = MaterialTheme.typography.headlineMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            repeat(4) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(155.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PulseColors.Surface),
                )
            }
        }
    }
}

@Composable
internal fun MessageBannerCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 52.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(PulseColors.Surface)
            .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(22.dp))
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            color = PulseColors.TextPrimary,
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = subtitle,
            color = PulseColors.TextSecondary,
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TvActionButton(
                text = primaryLabel,
                icon = if (secondaryLabel != null) Icons.Rounded.Explore else Icons.Rounded.Refresh,
                primary = true,
                onClick = onPrimaryClick,
            )
            if (secondaryLabel != null && onSecondaryClick != null) {
                TvActionButton(
                    text = secondaryLabel,
                    icon = Icons.Rounded.Refresh,
                    onClick = onSecondaryClick,
                )
            }
        }
    }
}
