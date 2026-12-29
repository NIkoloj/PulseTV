package com.pulsetv.twitch.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.FollowedChannel
import com.pulsetv.twitch.domain.model.TwitchGame
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun ChannelAvatarCard(
    channel: FollowedChannel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "Оффлайн",
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    Surface(
        onClick = onClick,
        modifier = modifier
            .width(128.dp)
            .zIndex(if (focused) 2f else 0f)
            .onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PulseColors.Surface,
            focusedContainerColor = PulseColors.SurfaceFocused,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(elevationColor = PulseColors.FocusGlow, elevation = 14.dp),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(0.75.dp, PulseColors.GlassBorder), shape = shape),
            focusedBorder = Border(BorderStroke(2.dp, PulseColors.FocusBorder), shape = shape),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(PulseColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                if (channel.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = channel.avatarUrl,
                        contentDescription = channel.broadcasterName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = channel.broadcasterName.take(1).uppercase(),
                        color = PulseColors.AccentSoft,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
            }

            Text(
                text = channel.broadcasterName,
                color = if (focused) Color.White else PulseColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            Text(
                text = subtitle,
                color = PulseColors.TextMuted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun CategoryCard(
    game: TwitchGame,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    surfaceModifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .width(128.dp)
            .zIndex(if (focused) 2f else 0f),
    ) {
        Surface(
            onClick = onClick,
            modifier = surfaceModifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .onFocusChanged { focused = it.isFocused },
            shape = ClickableSurfaceDefaults.shape(shape = shape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = PulseColors.SurfaceElevated,
                focusedContainerColor = PulseColors.SurfaceElevated,
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
            glow = ClickableSurfaceDefaults.glow(
                focusedGlow = Glow(elevationColor = PulseColors.FocusGlow, elevation = 16.dp),
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(
                    BorderStroke(
                        width = if (selected) 2.dp else 0.75.dp,
                        color = if (selected) Color.White.copy(alpha = 0.75f) else PulseColors.GlassBorder,
                    ),
                    shape = shape,
                ),
                focusedBorder = Border(BorderStroke(2.2.dp, PulseColors.FocusBorder), shape = shape),
            ),
        ) {
            AsyncImage(
                model = game.boxArtUrl(),
                contentDescription = game.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = game.name,
            color = when {
                focused -> Color.White
                selected -> PulseColors.AccentSoft
                else -> PulseColors.TextPrimary
            },
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
