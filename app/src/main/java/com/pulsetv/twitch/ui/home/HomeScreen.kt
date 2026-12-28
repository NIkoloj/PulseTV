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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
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
    contentFocusRequester: FocusRequester,
    navFocusRequester: FocusRequester,
    onStreamSelected: (TwitchStream) -> Unit,
    onNavigateToBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val hasLiveFollowed = state.liveStreams.isNotEmpty()
    val hasRecommended = state.frequentAndRecommended.isNotEmpty()

    // Automatically move initial focus onto the first live stream card once the feed arrives
    LaunchedEffect(hasLiveFollowed, hasRecommended, state.isLoading) {
        if (!state.isLoading && (hasLiveFollowed || hasRecommended)) {
            runCatching { contentFocusRequester.requestFocus() }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "hero", contentType = "hero") {
                HeroShowcase(stream = state.heroStream)
            }

            when {
                state.isLoading && !hasLiveFollowed && !hasRecommended -> {
                    item(key = "loading") {
                        LoadingRowPlaceholder(title = "Загружаем ваши каналы…")
                    }
                }

                state.error != null && !hasLiveFollowed && !hasRecommended -> {
                    item(key = "error") {
                        MessageBannerCard(
                            title = "Не удалось загрузить ленту",
                            subtitle = state.error.orEmpty(),
                            primaryLabel = "Повторить",
                            onPrimaryClick = { viewModel.refresh() },
                            primaryModifier = Modifier
                                .focusRequester(contentFocusRequester)
                                .focusProperties { up = navFocusRequester },
                        )
                    }
                }

                else -> {
                    // Row 1: Followed Live Channels
                    if (hasLiveFollowed) {
                        item(key = "live_row", contentType = "stream_row") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader(
                                    title = "В эфире · Отслеживаемые",
                                    count = state.liveStreams.size,
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    itemsIndexed(
                                        items = state.liveStreams,
                                        key = { _, s -> s.userId },
                                        contentType = { _, _ -> "stream_card" },
                                    ) { index, stream ->
                                        val surfaceMod = Modifier
                                            .then(if (index == 0) Modifier.focusRequester(contentFocusRequester) else Modifier)
                                            .focusProperties { up = navFocusRequester }

                                        StreamCard(
                                            stream = stream,
                                            onClick = { onStreamSelected(stream) },
                                            onFocused = { viewModel.onStreamFocused(stream) },
                                            surfaceModifier = surfaceMod,
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!hasRecommended) {
                        item(key = "empty_live") {
                            MessageBannerCard(
                                title = "Сейчас никто из ваших каналов не в эфире",
                                subtitle = "Откройте «Обзор», чтобы посмотреть популярные стримы прямо сейчас.",
                                primaryLabel = "Открыть Обзор",
                                onPrimaryClick = onNavigateToBrowse,
                                secondaryLabel = "Обновить",
                                onSecondaryClick = { viewModel.refresh() },
                                primaryModifier = Modifier
                                    .focusRequester(contentFocusRequester)
                                    .focusProperties { up = navFocusRequester },
                            )
                        }
                    }

                    // Row 2: Unified Frequently Watched (Non-Followed) + Recommended Live Channels
                    if (hasRecommended) {
                        val isTopFocusableRow = !hasLiveFollowed
                        item(key = "recommended_row", contentType = "recommended_row") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader(
                                    title = "Часто смотрите и рекомендации",
                                    count = state.frequentAndRecommended.size,
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    itemsIndexed(
                                        items = state.frequentAndRecommended,
                                        key = { _, item -> "rec_${item.stream.userId}" },
                                        contentType = { _, _ -> "stream_card" },
                                    ) { index, item ->
                                        val surfaceMod = Modifier
                                            .then(
                                                if (isTopFocusableRow && index == 0) {
                                                    Modifier.focusRequester(contentFocusRequester)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .then(
                                                if (isTopFocusableRow) {
                                                    Modifier.focusProperties { up = navFocusRequester }
                                                } else {
                                                    Modifier
                                                }
                                            )

                                        StreamCard(
                                            stream = item.stream,
                                            onClick = { onStreamSelected(item.stream) },
                                            onFocused = { viewModel.onStreamFocused(item.stream) },
                                            surfaceModifier = surfaceMod,
                                            badgeText = if (item.fromHistory) "Вы смотрели" else null,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Row 3: Offline Followed & Recently Watched Channels
            if (state.offlineChannels.isNotEmpty()) {
                item(key = "offline_row", contentType = "offline_row") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Оффлайн",
                            count = state.offlineChannels.size,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 48.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            itemsIndexed(
                                items = state.offlineChannels,
                                key = { _, ch -> "off_${ch.broadcasterLogin}" },
                                contentType = { _, _ -> "offline_channel" },
                            ) { _, channel ->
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

        state.statusNotice?.let { notice ->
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
        modifier = modifier.padding(horizontal = 48.dp),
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
        modifier = Modifier.padding(horizontal = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            color = PulseColors.TextSecondary,
            style = MaterialTheme.typography.headlineMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(4) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(140.dp)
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
    primaryModifier: Modifier = Modifier,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 48.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(PulseColors.Surface)
            .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(22.dp))
            .padding(28.dp),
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
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TvActionButton(
                text = primaryLabel,
                icon = if (secondaryLabel != null) Icons.Rounded.Explore else Icons.Rounded.Refresh,
                primary = true,
                onClick = onPrimaryClick,
                modifier = primaryModifier,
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
