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
    cardWidth: Dp = 246.dp,
    compact: Boolean = false,
    badgeText: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .width(cardWidth)
            .zIndex(if (focused) 2f else 0f),
    ) {
        // Single native TV Surface focus target (eliminates nested clickable/focusable traps!)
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
                containerColor = PulseColors.SurfaceElevated,
                focusedContainerColor = PulseColors.SurfaceElevated,
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            border = ClickableSurfaceDefaults.border(
                border = Border(BorderStroke(1.dp, PulseColors.GlassBorder), shape = cardShape),
                focusedBorder = Border(BorderStroke(2.5.dp, PulseColors.FocusBorder), shape = cardShape),
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = stream.cardThumbnailUrl(),
                    contentDescription = stream.userName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xBD07080C)),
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
                        backgroundColor = Color(0xCC6D28D9),
                        textColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(9.dp),
                    )
                }

                val uptime = remember(stream.startedAtIso) { formatUptime(stream.startedAtIso) }
                if (uptime.isNotBlank() && !compact) {
                    MetaChip(
                        text = uptime,
                        backgroundColor = Color(0xB007080C),
                        textColor = PulseColors.TextPrimary.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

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
                    color = if (focused) Color.White else PulseColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Text(
                        text = stream.title.ifBlank { "Прямой эфир" },
                        color = PulseColors.TextSecondary,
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
