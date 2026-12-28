package com.pulsetv.twitch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pulsetv.twitch.ui.PulseTvRoot
import com.pulsetv.twitch.ui.theme.PulseTvTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as PulseTvApp).container
        setContent {
            PulseTvTheme {
                PulseTvRoot(container = appContainer)
            }
        }
    }
}
