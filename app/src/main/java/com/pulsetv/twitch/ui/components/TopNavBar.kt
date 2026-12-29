package com.pulsetv.twitch.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.UserProfile
import com.pulsetv.twitch.ui.theme.PulseColors

enum class TopTab(val label: String, val icon: ImageVector) {
    HOME("Главная", Icons.Rounded.Home),
    BROWSE("Обзор", Icons.Rounded.Explore),
    SEARCH("Поиск", Icons.Rounded.Search),
}

@Composable
fun TopNavBar(
    selectedTab: TopTab,
    user: UserProfile?,
    updateAvailableVersion: String?,
    navFocusRequester: FocusRequester,
    contentFocusRequester: FocusRequester,
    onSelectTab: (TopTab) -> Unit,
    onRefreshClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val downModifier = Modifier
        .focusProperties {
            down = contentFocusRequester
        }
        .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyDown &&
                keyEvent.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN
            ) {
                runCatching { contentFocusRequester.requestFocus() }.isSuccess
            } else {
                false
            }
        }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 48.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Minimalist Apple TV monochrome brand mark
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(17.dp),
                )
            }
            Text(
                text = "Pulse",
                color = PulseColors.TextPrimary,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                ),
            )
        }

        // Apple TV+ Centered Liquid Glass Tab Capsule (text-first, zero clutter)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(PulseColors.GlassFill)
                .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(999.dp))
                .padding(horizontal = 5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TopTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                TopTabPill(
                    tab = tab,
                    selected = isSelected,
                    onClick = { onSelectTab(tab) },
                    modifier = (if (isSelected) Modifier.focusRequester(navFocusRequester) else Modifier)
                        .then(downModifier),
                )
            }
        }

        // Right glass utility controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!updateAvailableVersion.isNullOrBlank()) {
                UpdateAvailablePill(
                    version = updateAvailableVersion,
                    onClick = onUpdateClick,
                    modifier = downModifier,
                )
            }
            NavIconPill(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Обновить",
                onClick = onRefreshClick,
                modifier = downModifier,
            )
            ProfilePill(
                user = user,
                onClick = onSettingsClick,
                modifier = downModifier,
            )
        }
    }
}

@Composable
private fun TopTabPill(
    tab: TopTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = pillShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) PulseColors.GlassFillSelected else Color.Transparent,
            contentColor = if (selected) Color.White else PulseColors.TextSecondary,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
            pressedContainerColor = Color(0xFFE5E5EA),
            pressedContentColor = Color.Black,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(elevationColor = PulseColors.FocusGlow, elevation = 12.dp),
        ),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border.None),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun UpdateAvailablePill(
    version: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = pillShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0x33FFFFFF),
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color(0x40FFFFFF)), shape = pillShape),
            focusedBorder = Border.None,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = version,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NavIconPill(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(36.dp),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PulseColors.GlassFill,
            contentColor = PulseColors.TextPrimary,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(elevationColor = PulseColors.FocusGlow, elevation = 12.dp),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, PulseColors.GlassBorder), shape = CircleShape),
            focusedBorder = Border.None,
        ),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun ProfilePill(
    user: UserProfile?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = pillShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PulseColors.GlassFill,
            contentColor = PulseColors.TextPrimary,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(elevationColor = PulseColors.FocusGlow, elevation = 12.dp),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, PulseColors.GlassBorder), shape = pillShape),
            focusedBorder = Border.None,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!user?.avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = user?.avatarUrl,
                    contentDescription = user?.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(PulseColors.SurfaceElevated),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(PulseColors.SurfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = PulseColors.TextPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Text(
                text = user?.displayName?.takeIf { it.isNotBlank() } ?: "Настройки",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}
