package com.pulsetv.twitch.ui.auth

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.pulsetv.twitch.ui.components.QrCodeView
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.theme.PulseColors

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A1438),
                        PulseColors.Background,
                    ),
                )
            )
            .padding(horizontal = 64.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (state.missingClientId) {
            MissingClientIdCard()
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(PulseColors.Surface.copy(alpha = 0.92f))
                    .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 52.dp, vertical = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(56.dp),
            ) {
                // Left column: Branding + Instructions + Giant Code
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PulseColors.Accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Text(
                            text = "PulseTV",
                            color = PulseColors.TextPrimary,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                    }

                    Text(
                        text = "Вход в аккаунт Twitch",
                        color = PulseColors.TextPrimary,
                        style = MaterialTheme.typography.displayMedium,
                    )

                    Text(
                        text = "1. Отсканируйте QR-код камерой телефона или откройте ${state.deviceCode?.verificationUri ?: "twitch.tv/activate"}\n" +
                            "2. Подтвердите вход — приложение обновится автоматически.",
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.bodyLarge,
                    )

                    val userCode = state.deviceCode?.userCode.orEmpty()
                    if (userCode.isNotBlank()) {
                        val formatted = if (userCode.length == 8) {
                            "${userCode.substring(0, 4)}  ${userCode.substring(4)}"
                        } else {
                            userCode
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(PulseColors.SurfaceElevated)
                                .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 28.dp, vertical = 16.dp),
                        ) {
                            Text(
                                text = formatted,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                                letterSpacing = 4.sp,
                            )
                        }
                    }

                    if (state.error != null) {
                        Text(
                            text = state.error.orEmpty(),
                            color = PulseColors.LiveCrimson,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else if (state.statusText.isNotBlank()) {
                        val minutes = state.remainingSeconds / 60
                        val seconds = state.remainingSeconds % 60
                        val timerSuffix = if (state.remainingSeconds > 0) {
                            " · %d:%02d".format(minutes, seconds)
                        } else {
                            ""
                        }
                        Text(
                            text = "${state.statusText}$timerSuffix",
                            color = PulseColors.AccentSoft,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    TvActionButton(
                        text = if (state.loading) "Загрузка…" else "Обновить код",
                        icon = Icons.Rounded.Refresh,
                        primary = state.error != null,
                        onClick = { viewModel.startDeviceAuth() },
                    )
                }

                // Right column: Crisp Apple TV style QR Card
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val qrContent = state.deviceCode?.verificationUriComplete
                        ?: "https://www.twitch.tv/activate"
                    QrCodeView(
                        content = qrContent,
                        size = 248.dp,
                    )
                    Text(
                        text = "Быстрый вход по QR",
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun MissingClientIdCard() {
    Column(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(PulseColors.Surface)
            .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(24.dp))
            .padding(44.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Требуется Twitch Client ID",
            color = PulseColors.TextPrimary,
            style = MaterialTheme.typography.displayMedium,
        )
        Text(
            text = "Для официального входа через Twitch Device Code (twitch.tv/activate) добавьте ваш бесплатный Client ID в файл local.properties и пересоберите приложение:",
            color = PulseColors.TextSecondary,
            style = MaterialTheme.typography.bodyLarge,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(PulseColors.SurfaceElevated)
                .padding(20.dp),
        ) {
            Text(
                text = "1. Откройте dev.twitch.tv/console/apps\n" +
                    "2. Нажмите Register Your Application (Client Type: Public, Redirect: http://localhost)\n" +
                    "3. Скопируйте Client ID в local.properties:\n\n" +
                    "TWITCH_CLIENT_ID=ваш_client_id",
                color = PulseColors.AccentSoft,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}
