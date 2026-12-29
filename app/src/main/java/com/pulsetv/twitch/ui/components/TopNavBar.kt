package com.pulsetv.twitch.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.UserProfile
import com.pulsetv.twitch.ui.theme.PulseColors

enum class TopTab(val label: String, val icon: ImageVector? = null) {
    HOME("Сейчас"),
    BROWSE("Категории"),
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
    onUpdateClick: () -> Unit,
    onSettingsClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val downModifier = Modifier
        .focusProperties {
            canFocus = enabled
            down = contentFocusRequester
        }
        .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                runCatching { contentFocusRequester.requestFocus() }.isSuccess
            } else {
                false
            }
        }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(RoundedCornerShape(999.dp))
                .background(PulseColors.GlassNav)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            TopTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                NavSurface(
                    onClick = { onSelectTab(tab) },
                    selected = selected,
                    modifier = (if (selected) Modifier.focusRequester(navFocusRequester) else Modifier)
                        .then(downModifier),
                ) {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .padding(horizontal = if (tab.icon == null) 20.dp else 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (tab.icon != null) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!updateAvailableVersion.isNullOrBlank()) {
                TvActionButton(
                    text = null,
                    icon = Icons.Rounded.SystemUpdate,
                    contentDescription = "Обновить приложение до $updateAvailableVersion",
                    onClick = onUpdateClick,
                    modifier = downModifier,
                )
            }
            NavSurface(
                onClick = onSettingsClick,
                selected = false,
                modifier = downModifier.size(42.dp),
            ) {
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    if (!user?.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = user?.avatarUrl,
                            contentDescription = "Настройки",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(36.dp).clip(CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Настройки",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavSurface(
    onClick: () -> Unit,
    selected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color(0x3DFFFFFF) else Color.Transparent,
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
            pressedContainerColor = Color(0xFFE5E5EA),
            pressedContentColor = Color.Black,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border.None),
    ) {
        content()
    }
}
