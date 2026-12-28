package com.pulsetv.twitch.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.domain.model.formatUptime
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun HeroShowcase(
    stream: TwitchStream?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(315.dp)
            .background(PulseColors.Background),
    ) {
        Crossfade(
            targetState = stream,
            animationSpec = tween(durationMillis = 280),
            label = "heroBackdrop",
        ) { target ->
            if (target != null) {
                AsyncImage(
                    model = target.heroThumbnailUrl(),
                    contentDescription = target.userName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF1A1536), PulseColors.Background),
                            )
                        )
                )
            }
        }

        // Left cinematic vignette (Netflix / Apple TV readability scrim)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to PulseColors.Background.copy(alpha = 0.96f),
                        0.42f to PulseColors.Background.copy(alpha = 0.72f),
                        0.72f to PulseColors.Background.copy(alpha = 0.18f),
                        1.0f to Color.Transparent,
                    )
                )
        )

        // Top subtle scrim for Floating TopNavBar legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            PulseColors.Background.copy(alpha = 0.85f),
                            Color.Transparent,
                        )
                    )
                )
        )

        // Bottom seamless merge into obsidian canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            PulseColors.Background.copy(alpha = 0.82f),
                            PulseColors.Background,
                        )
                    )
                )
        )

        if (stream != null) {
            val uptime = remember(stream.startedAtIso) { formatUptime(stream.startedAtIso) }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 52.dp, bottom = 22.dp, end = 48.dp)
                    .widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LivePill(viewerCount = stream.viewerCount)
                    if (stream.gameName.isNotBlank()) {
                        MetaChip(text = stream.gameName)
                    }
                    if (uptime.isNotBlank()) {
                        MetaChip(
                            text = uptime,
                            textColor = PulseColors.TextSecondary,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (stream.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = stream.avatarUrl,
                            contentDescription = stream.userName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(PulseColors.SurfaceElevated),
                        )
                    }
                    Text(
                        text = stream.userName,
                        color = PulseColors.TextPrimary,
                        style = MaterialTheme.typography.displayMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = stream.title.ifBlank { "Прямой эфир" },
                    color = PulseColors.TextPrimary.copy(alpha = 0.86f),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Нажмите OK на карточке, чтобы открыть стрим мгновенно",
                    color = PulseColors.TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
        }
    }
}
