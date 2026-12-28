package com.pulsetv.twitch.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.MaterialTheme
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "avatarCardScale",
    )

    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .width(136.dp)
            .zIndex(if (focused) 2f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (focused) PulseColors.SurfaceFocused else PulseColors.Surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) PulseColors.FocusBorder else PulseColors.GlassBorder,
                shape = shape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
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
            text = "Оффлайн",
            color = PulseColors.TextMuted,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

@Composable
fun CategoryCard(
    game: TwitchGame,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "catScale",
    )

    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .width(138.dp)
            .zIndex(if (focused) 2f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(shape)
                .background(PulseColors.SurfaceElevated)
                .border(
                    width = when {
                        focused -> 2.5.dp
                        selected -> 2.dp
                        else -> 1.dp
                    },
                    color = when {
                        focused -> PulseColors.FocusBorder
                        selected -> PulseColors.Accent
                        else -> PulseColors.GlassBorder
                    },
                    shape = shape,
                ),
        ) {
            AsyncImage(
                model = game.boxArtUrl(),
                contentDescription = game.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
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
