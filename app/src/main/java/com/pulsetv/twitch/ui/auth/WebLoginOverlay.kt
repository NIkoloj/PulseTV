package com.pulsetv.twitch.ui.auth

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.pulsetv.twitch.ui.components.TvActionButton
import com.pulsetv.twitch.ui.theme.PulseColors
import kotlinx.coroutines.delay

internal fun extractTwitchAuthToken(cookieHeader: String?): String? {
    if (cookieHeader.isNullOrBlank()) return null
    return cookieHeader.split(';')
        .map { it.trim() }
        .firstOrNull { it.startsWith("auth-token=") }
        ?.substringAfter("auth-token=")
        ?.trim()
        ?.takeIf { it.length >= 16 }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebLoginOverlay(
    onTokenCaptured: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var captured by remember { mutableStateOf(false) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onDismiss()
        }
    }

    // Poll CookieManager every 1s because Twitch sets auth-token asynchronously in its React SPA
    LaunchedEffect(Unit) {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        while (!captured) {
            delay(1_000L)
            val token = extractTwitchAuthToken(cookieManager.getCookie("https://www.twitch.tv"))
                ?: extractTwitchAuthToken(cookieManager.getCookie("https://m.twitch.tv"))
            if (token != null) {
                captured = true
                onTokenCaptured(token)
                break
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE605060A))
            .padding(horizontal = 42.dp, vertical = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(PulseColors.Surface)
                .border(1.dp, PulseColors.GlassBorder, RoundedCornerShape(22.dp)),
        ) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PulseColors.SurfaceElevated)
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Вход через Twitch.tv (1440p/4K и Turbo)",
                        color = PulseColors.TextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Войдите в свой аккаунт на официальной странице — окно закроется автоматически после входа.",
                        color = PulseColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TvActionButton(
                    text = "Закрыть",
                    icon = Icons.Rounded.Close,
                    onClick = onDismiss,
                )
            }

            // Lazy-initialized official Twitch login WebView
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        isFocusable = true
                        isFocusableInTouchMode = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            userAgentString =
                                "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                        }
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (captured) return
                                val cm = CookieManager.getInstance()
                                val token = extractTwitchAuthToken(cm.getCookie("https://www.twitch.tv"))
                                    ?: extractTwitchAuthToken(cm.getCookie("https://m.twitch.tv"))
                                if (token != null) {
                                    captured = true
                                    onTokenCaptured(token)
                                }
                            }
                        }
                        loadUrl("https://m.twitch.tv/login")
                        requestFocus()
                        webViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }
}
