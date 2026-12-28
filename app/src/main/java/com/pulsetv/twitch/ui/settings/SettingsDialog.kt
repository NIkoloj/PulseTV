package com.pulsetv.twitch.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.QualityPreference
import com.pulsetv.twitch.domain.model.UserProfile
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun SettingsOverlay(
    user: UserProfile?,
    preferences: PlayerPreferences,
    onSelectQuality: (QualityPreference) -> Unit,
    onToggleLowLatency: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8040509)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(0.68f)
                .clip(RoundedCornerShape(26.dp))
                .background(PulseColors.Surface)
                .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(26.dp))
                .padding(36.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // User Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!user?.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = user?.avatarUrl,
                        contentDescription = user?.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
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
            }

            // Default Quality Selection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Качество видео по умолчанию",
                    color = PulseColors.TextSecondary,
                    style = MaterialTheme.typography.labelLarge,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QualityPreference.entries.forEach { option ->
                        SettingsChoiceRow(
                            label = option.label,
                            selected = preferences.qualityPreference == option,
                            onClick = { onSelectQuality(option) },
                        )
                    }
                }
            }

            // Low Latency Toggle
            SettingsChoiceRow(
                label = "Низкая задержка (Low Latency)",
                selected = preferences.lowLatencyEnabled,
                trailingText = if (preferences.lowLatencyEnabled) "Вкл" else "Выкл",
                onClick = { onToggleLowLatency(!preferences.lowLatencyEnabled) },
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvActionButton(
                    text = "Выйти из аккаунта",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = onLogout,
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

@Composable
private fun SettingsChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    trailingText: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val bg = when {
        focused -> Color.White
        selected -> PulseColors.SurfaceElevated
        else -> Color(0xFF0C0E16)
    }
    val fg = if (focused) PulseColors.Background else PulseColors.TextPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected && !focused) PulseColors.Accent else PulseColors.GlassBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.titleMedium,
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                color = if (focused) PulseColors.Background else if (selected) PulseColors.Success else PulseColors.TextMuted,
                style = MaterialTheme.typography.labelLarge,
            )
        } else if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = if (focused) PulseColors.Background else PulseColors.AccentSoft,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
