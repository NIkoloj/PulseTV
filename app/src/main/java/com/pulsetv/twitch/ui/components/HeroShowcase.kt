package com.pulsetv.twitch.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.domain.model.formatUptime
import com.pulsetv.twitch.domain.model.formatViewerCount
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun HeroShowcase(
    stream: TwitchStream?,
    modifier: Modifier = Modifier,
) {
    // Full-bleed Apple TV+ editorial hero (45% of 1080p logical height)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(244.dp)
            .background(PulseColors.Background),
    ) {
        Crossfade(
            targetState = stream,
            animationSpec = tween(durationMillis = 300),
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
                                colors = listOf(Color(0xFF1A1B20), PulseColors.Background),
                            )
                        )
                )
            }
        }

        // Apple TV+ left editorial readability vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to PulseColors.Background.copy(alpha = 0.94f),
                        0.40f to PulseColors.Background.copy(alpha = 0.68f),
                        0.72f to PulseColors.Background.copy(alpha = 0.14f),
                        1.0f to Color.Transparent,
                    )
                )
        )

        // Subtle top fade for floating glass TopNavBar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            PulseColors.Background.copy(alpha = 0.80f),
                            Color.Transparent,
                        )
                    )
                )
        )

        // Bottom seamless OLED black merge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            PulseColors.Background.copy(alpha = 0.84f),
                            PulseColors.Background,
                        )
                    )
                )
        )

        if (stream != null) {
            val uptime = remember(stream.startedAtIso) { formatUptime(stream.startedAtIso) }
            val metaLine = remember(stream.viewerCount, stream.gameName, uptime) {
                buildList {
                    if (stream.viewerCount > 0) add("${formatViewerCount(stream.viewerCount)} зрителей")
                    if (stream.gameName.isNotBlank()) add(stream.gameName)
                    if (uptime.isNotBlank()) add(uptime)
                }.joinToString("  ·  ")
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 48.dp, bottom = 14.dp, end = 48.dp)
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                // Clean Apple TV+ inline editorial metadata line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(PulseColors.LiveCrimson)
                    )
                    Text(
                        text = if (metaLine.isNotBlank()) "LIVE  ·  $metaLine" else "LIVE",
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.4.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(PulseColors.SurfaceElevated),
                        )
                    }
                    Text(
                        text = stream.userName,
                        color = Color.White,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 31.sp,
                            letterSpacing = (-0.6).sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = stream.title.ifBlank { "Прямой эфир" },
                    color = PulseColors.TextPrimary.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
