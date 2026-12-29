package com.pulsetv.twitch.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.domain.model.formatUptime
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun StreamCard(
    stream: TwitchStream,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
    surfaceModifier: Modifier = Modifier,
    cardWidth: Dp = 248.dp,
    compact: Boolean = false,
    badgeText: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .width(cardWidth)
            .zIndex(if (focused) 2f else 0f),
    ) {
        // Apple TV+ focus-lifted artwork tile with specular white border & soft ambient glow
        Surface(
            onClick = onClick,
            modifier = surfaceModifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .onFocusChanged { state ->
                    focused = state.isFocused
                    if (state.isFocused) onFocused()
                },
            shape = ClickableSurfaceDefaults.shape(shape = cardShape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = PulseColors.Surface,
                focusedContainerColor = PulseColors.Surface,
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
            glow = ClickableSurfaceDefaults.glow(
                focusedGlow = Glow(elevationColor = PulseColors.FocusGlow, elevation = 16.dp),
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(BorderStroke(0.75.dp, PulseColors.GlassBorder), shape = cardShape),
                focusedBorder = Border(BorderStroke(2.2.dp, PulseColors.FocusBorder), shape = cardShape),
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = stream.cardThumbnailUrl(),
                    contentDescription = stream.userName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                // Subtle bottom cinema vignette
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xB3000000)),
                            )
                        )
                )

                LivePill(
                    viewerCount = stream.viewerCount,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp),
                )

                if (!badgeText.isNullOrBlank()) {
                    MetaChip(
                        text = badgeText,
                        backgroundColor = Color(0xCC1E2026),
                        textColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(9.dp),
                    )
                }

                val uptime = remember(stream.startedAtIso) { formatUptime(stream.startedAtIso) }
                if (uptime.isNotBlank() && !compact) {
                    Text(
                        text = uptime,
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(9.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (stream.avatarUrl.isNotBlank() && !compact) {
                AsyncImage(
                    model = stream.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(PulseColors.SurfaceElevated),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stream.userName,
                    color = if (focused) Color.White else PulseColors.TextPrimary.copy(alpha = 0.90f),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Text(
                        text = stream.title.ifBlank { "Прямой эфир" },
                        color = if (focused) PulseColors.TextPrimary.copy(alpha = 0.78f) else PulseColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (stream.gameName.isNotBlank()) {
                    Text(
                        text = stream.gameName,
                        color = if (focused) PulseColors.AccentSoft else PulseColors.TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
