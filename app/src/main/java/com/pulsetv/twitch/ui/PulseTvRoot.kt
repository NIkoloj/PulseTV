package com.pulsetv.twitch.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulsetv.twitch.di.AppContainer
import com.pulsetv.twitch.domain.model.AuthSession
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.auth.LoginScreen
import com.pulsetv.twitch.ui.auth.LoginViewModel
import com.pulsetv.twitch.ui.browse.BrowseScreen
import com.pulsetv.twitch.ui.browse.BrowseViewModel
import com.pulsetv.twitch.ui.components.TopNavBar
import com.pulsetv.twitch.ui.components.TopTab
import com.pulsetv.twitch.ui.home.HomeScreen
import com.pulsetv.twitch.ui.home.HomeViewModel
import com.pulsetv.twitch.ui.player.PlayerScreen
import com.pulsetv.twitch.ui.player.PlayerViewModel
import com.pulsetv.twitch.ui.search.SearchScreen
import com.pulsetv.twitch.ui.search.SearchViewModel
import com.pulsetv.twitch.ui.settings.SettingsOverlay
import com.pulsetv.twitch.ui.theme.PulseColors
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private sealed interface SessionLoadState {
    data object Loading : SessionLoadState
    data class Ready(val session: AuthSession?) : SessionLoadState
}

@Composable
fun PulseTvRoot(container: AppContainer) {
    val sessionState by remember(container) {
        container.repository.sessionFlow.map<AuthSession?, SessionLoadState> { SessionLoadState.Ready(it) }
    }.collectAsStateWithLifecycle(initialValue = SessionLoadState.Loading)

    val preferences by container.repository.preferencesFlow
        .collectAsStateWithLifecycle(initialValue = PlayerPreferences())

    var selectedTab by remember { mutableStateOf(TopTab.FOLLOWING) }
    var activeStream by remember { mutableStateOf<TwitchStream?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseColors.Background),
    ) {
        when (val state = sessionState) {
            SessionLoadState.Loading -> {
                // Ultra-fast obsidian launch frame while DataStore emits cached session
            }

            is SessionLoadState.Ready -> {
                val session = state.session
                if (session == null) {
                    activeStream = null
                    showSettings = false
                    val loginViewModel: LoginViewModel = viewModel(
                        key = "login",
                        factory = simpleFactory { LoginViewModel(container.repository) },
                    )
                    LoginScreen(viewModel = loginViewModel)
                } else if (activeStream != null) {
                    val stream = activeStream!!
                    val playerViewModel: PlayerViewModel = viewModel(
                        key = "player_${stream.userLogin}",
                        factory = simpleFactory { PlayerViewModel(stream, container.repository) },
                    )
                    PlayerScreen(
                        viewModel = playerViewModel,
                        httpClient = container.httpClient,
                        onBack = { activeStream = null },
                    )
                } else {
                    val homeViewModel: HomeViewModel = viewModel(
                        key = "home_${session.user.id}",
                        factory = simpleFactory { HomeViewModel(container.repository) },
                    )
                    val browseViewModel: BrowseViewModel = viewModel(
                        key = "browse_${session.user.id}",
                        factory = simpleFactory { BrowseViewModel(container.repository) },
                    )
                    val searchViewModel: SearchViewModel = viewModel(
                        key = "search_${session.user.id}",
                        factory = simpleFactory { SearchViewModel(container.repository) },
                    )

                    BackHandler(enabled = showSettings || selectedTab != TopTab.FOLLOWING) {
                        when {
                            showSettings -> showSettings = false
                            selectedTab != TopTab.FOLLOWING -> selectedTab = TopTab.FOLLOWING
                        }
                    }

                    when (selectedTab) {
                        TopTab.FOLLOWING -> HomeScreen(
                            viewModel = homeViewModel,
                            onStreamSelected = { activeStream = it },
                            onNavigateToBrowse = { selectedTab = TopTab.BROWSE },
                        )

                        TopTab.BROWSE -> BrowseScreen(
                            viewModel = browseViewModel,
                            onStreamSelected = { activeStream = it },
                        )

                        TopTab.SEARCH -> SearchScreen(
                            viewModel = searchViewModel,
                            onStreamSelected = { activeStream = it },
                        )
                    }

                    // Apple TV+ Floating Top Navigation Bar overlaid cleanly
                    TopNavBar(
                        selectedTab = selectedTab,
                        user = session.user,
                        onSelectTab = { selectedTab = it },
                        onRefreshClick = {
                            when (selectedTab) {
                                TopTab.FOLLOWING -> homeViewModel.refresh()
                                TopTab.BROWSE -> browseViewModel.refresh()
                                TopTab.SEARCH -> searchViewModel.clearQuery()
                            }
                        },
                        onSettingsClick = { showSettings = true },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    if (showSettings) {
                        SettingsOverlay(
                            user = session.user,
                            preferences = preferences,
                            onSelectQuality = { quality ->
                                coroutineScope.launch { container.repository.setQualityPreference(quality) }
                            },
                            onToggleLowLatency = { enabled ->
                                coroutineScope.launch { container.repository.setLowLatencyEnabled(enabled) }
                            },
                            onLogout = {
                                showSettings = false
                                coroutineScope.launch { container.repository.logout() }
                            },
                            onDismiss = { showSettings = false },
                        )
                    }
                }
            }
        }
    }
}

private inline fun <reified T : ViewModel> simpleFactory(
    crossinline create: () -> T,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = create() as VM
}
