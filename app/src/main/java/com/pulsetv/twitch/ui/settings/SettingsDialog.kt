package com.pulsetv.twitch.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.BuildConfig
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.QualityPreference
import com.pulsetv.twitch.domain.model.UserProfile
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun SettingsOverlay(
    user: UserProfile?,
    preferences: PlayerPreferences,
    hasWebSession: Boolean,
    updateStatusLabel: String,
    onSelectQuality: (QualityPreference) -> Unit,
    onToggleLowLatency: (Boolean) -> Unit,
    onToggleLivePreview: (Boolean) -> Unit,
    onWebSessionClick: () -> Unit,
    onCheckUpdates: () -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
) {
    val firstItemFocus = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC2040509))
            .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 650.dp)
                .fillMaxWidth(0.74f)
                .clip(RoundedCornerShape(26.dp))
                .background(PulseColors.Surface)
                .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(26.dp))
                .verticalScroll(scrollState)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // User Header + Version
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!user?.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = user?.avatarUrl,
                        contentDescription = user?.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(PulseColors.SurfaceElevated),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.displayName ?: "Аккаунт Twitch",
                        color = PulseColors.TextPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    if (!user?.login.isNullOrBlank()) {
                        Text(
                            text = "@${user?.login}",
                            color = PulseColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    color = PulseColors.TextMuted,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            // Default Quality Selection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Качество видео по умолчанию",
                    color = PulseColors.TextSecondary,
                    style = MaterialTheme.typography.labelLarge,
                )
                QualityPreference.entries.forEachIndexed { idx, option ->
                    SettingsChoiceRow(
                        label = option.label,
                        selected = preferences.qualityPreference == option,
                        onClick = { onSelectQuality(option) },
                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocus) else Modifier,
                    )
                }
            }

            // Optional 2nd Auth: Twitch.tv Web Session for 1440p/4K + Turbo/Sub
            SettingsChoiceRow(
                label = "Веб-вход Twitch.tv (1440p/4K и Turbo)",
                selected = hasWebSession,
                trailingText = if (hasWebSession) "Подключён (сбросить)" else "Войти",
                onClick = onWebSessionClick,
            )

            // Low Latency Toggle
            SettingsChoiceRow(
                label = "Низкая задержка (Low Latency)",
                selected = preferences.lowLatencyEnabled,
                trailingText = if (preferences.lowLatencyEnabled) "Вкл" else "Выкл",
                onClick = { onToggleLowLatency(!preferences.lowLatencyEnabled) },
            )

            // Muted live video behind the shelves while browsing
            SettingsChoiceRow(
                label = "Живой эфир за карточками (без звука)",
                selected = preferences.livePreviewEnabled,
                trailingText = if (preferences.livePreviewEnabled) "Вкл" else "Выкл",
                onClick = { onToggleLivePreview(!preferences.livePreviewEnabled) },
            )

            // OTA Update Check Row
            SettingsChoiceRow(
                label = "Обновления по воздуху (GitHub)",
                selected = false,
                trailingText = updateStatusLabel,
                onClick = onCheckUpdates,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvActionButton(
                    text = "Выйти",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = onLogout,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton(
                        text = "Проверить",
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = onCheckUpdates,
                    )
                    TvActionButton(
                        text = "Готово",
                        icon = Icons.Rounded.Close,
                        primary = true,
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) PulseColors.SurfaceElevated else Color(0xFF0C0E16),
            contentColor = PulseColors.TextPrimary,
            focusedContainerColor = Color.White,
            focusedContentColor = PulseColors.Background,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (selected) Color(0x66FFFFFF) else PulseColors.GlassBorder),
                shape = shape,
            ),
            focusedBorder = Border.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
            )
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelLarge,
                )
            } else if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
