package com.pulsetv.twitch.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.pulsetv.twitch.domain.model.FollowedChannel
import com.pulsetv.twitch.domain.model.TwitchGame
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.theme.PulseColors

object TileSize {
    val StreamWidth = 196.dp
    val StreamHeight = 110.dp
    val PosterWidth = 108.dp
    val PosterHeight = 144.dp
    val ChannelSize = 76.dp
    val Gap = 16.dp
}

@Composable
private fun Tile(
    onClick: () -> Unit,
    label: String,
    width: Dp,
    height: Dp,
    shape: Shape,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocus: (Boolean) -> Unit = {},
    content: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
            .zIndex(if (focused) 1f else 0f)
            .size(width, height)
            .onFocusChanged {
                if (focused != it.isFocused) {
                    focused = it.isFocused
                    onFocus(it.isFocused)
                }
            }
            .semantics { contentDescription = label },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PulseColors.Surface,
            contentColor = Color.White,
            focusedContainerColor = PulseColors.Surface,
            focusedContentColor = Color.White,
            pressedContainerColor = PulseColors.Surface,
            pressedContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(elevationColor = Color.Black.copy(alpha = 0.6f), elevation = 14.dp),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(0.5.dp, PulseColors.GlassBorder), shape = shape),
            focusedBorder = Border(BorderStroke(2.5.dp, Color.White), shape = shape),
        ),
    ) {
        content()
    }
}

/** A live stream: its picture and the channel's name. Everything else is shown on the stage. */
@Composable
fun StreamTile(
    stream: TwitchStream,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = TileSize.StreamWidth,
    height: Dp = TileSize.StreamHeight,
    onLongClick: (() -> Unit)? = null,
    onFocused: () -> Unit = {},
) {
    Tile(
        onClick = onClick,
        onLongClick = onLongClick,
        label = "${stream.userName}. ${stream.title}",
        width = width,
        height = height,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
        onFocus = { if (it) onFocused() },
    ) {
        Box(Modifier.fillMaxSize()) {
            val url = remember(stream.userLogin, stream.thumbnailUrlTemplate) { stream.cardThumbnailUrl() }
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.42f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.78f),
                        )
                    ),
            )
            Text(
                text = stream.userName,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
    }
}

/** Category poster. [game] == null is the «all streams» poster. */
@Composable
fun GameTile(
    game: TwitchGame?,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Tile(
        onClick = onClick,
        label = game?.name ?: "Все эфиры",
        width = TileSize.PosterWidth,
        height = TileSize.PosterHeight,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
        onFocus = { if (it) onFocused() },
    ) {
        if (game != null) {
            AsyncImage(
                model = game.boxArtUrl(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(PulseColors.SurfaceElevated).padding(12.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                Text(
                    text = "Все\nэфиры",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

/** A channel that is not live right now: just a face and a name. */
@Composable
fun ChannelTile(
    channel: FollowedChannel,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.width(TileSize.ChannelSize + 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Tile(
            onClick = onClick,
            label = "${channel.broadcasterName}, не в эфире",
            width = TileSize.ChannelSize,
            height = TileSize.ChannelSize,
            shape = CircleShape,
            modifier = modifier,
            onFocus = {
                focused = it
                if (it) onFocused()
            },
        ) {
            if (channel.avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (focused) 1f else 0.7f },
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = channel.broadcasterName.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineLarge,
                    )
                }
            }
        }
        Text(
            text = channel.broadcasterName,
            color = if (focused) Color.White else PulseColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
