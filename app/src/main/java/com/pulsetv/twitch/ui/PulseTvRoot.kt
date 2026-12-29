package com.pulsetv.twitch.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulsetv.twitch.data.update.AppReleaseInfo
import com.pulsetv.twitch.data.update.UpdateCheckResult
import com.pulsetv.twitch.di.AppContainer
import com.pulsetv.twitch.domain.model.AuthSession
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.auth.LoginScreen
import com.pulsetv.twitch.ui.auth.LoginViewModel
import com.pulsetv.twitch.ui.auth.WebLoginOverlay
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
import com.pulsetv.twitch.ui.stage.Stage
import com.pulsetv.twitch.ui.stage.StagePlayer
import com.pulsetv.twitch.ui.stage.StageShade
import com.pulsetv.twitch.ui.theme.PulseColors
import com.pulsetv.twitch.ui.update.UpdateOverlay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** What a screen wants to see behind itself. [keepPicture]: leave the last still, stop the video. */
data class StageRequest(
    val stream: TwitchStream?,
    val dim: Boolean = false,
    val keepPicture: Boolean = false,
)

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
    val webAuthToken by container.repository.webAuthTokenFlow
        .collectAsStateWithLifecycle(initialValue = null)

    var selectedTab by remember { mutableStateOf(TopTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showWebLogin by remember { mutableStateOf(false) }

    var availableRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateStatusLabel by remember {
        mutableStateOf(
            if (container.appUpdater.isConfigured) "Проверить" else "Не настроен GITHUB_REPO"
        )
    }

    val navFocusRequester = remember { FocusRequester() }
    val homeContentFocus = remember { FocusRequester() }
    val browseContentFocus = remember { FocusRequester() }
    val searchContentFocus = remember { FocusRequester() }

    val activeContentFocus = when (selectedTab) {
        TopTab.HOME -> homeContentFocus
        TopTab.BROWSE -> browseContentFocus
        TopTab.SEARCH -> searchContentFocus
    }

    val coroutineScope = rememberCoroutineScope()

    // One player for browsing and watching: the picture never restarts between the two
    val context = LocalContext.current
    val player = remember {
        StagePlayer(context.applicationContext, container.httpClient, container.repository, coroutineScope)
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
    LaunchedEffect(preferences) { player.updatePreferences(preferences) }
    LifecycleStartEffect(Unit) {
        player.resume()
        onStopOrDispose { player.suspend() }
    }

    fun checkForUpdates(openDialogIfFound: Boolean) {
        coroutineScope.launch {
            updateStatusLabel = "Проверяем…"
            when (val res = container.appUpdater.checkForUpdate()) {
                UpdateCheckResult.NotConfigured -> {
                    updateStatusLabel = "Укажите GITHUB_REPO"
                }
                UpdateCheckResult.UpToDate -> {
                    updateStatusLabel = "Актуальная версия"
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    availableRelease = res.release
                    updateStatusLabel = "Доступна ${res.release.tagName}"
                    if (openDialogIfFound) {
                        showSettings = false
                        showUpdateDialog = true
                    }
                }
                is UpdateCheckResult.Error -> {
                    updateStatusLabel = "Ошибка проверки"
                }
            }
        }
    }

    // Migrate legacy DataStore once if upgrading from v1.0-v1.3, then check OTA updates
    LaunchedEffect(Unit) {
        container.repository.ensureStorageMigrated()
        if (container.appUpdater.isConfigured) {
            checkForUpdates(openDialogIfFound = false)
        }
    }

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
                    LaunchedEffect(Unit) {
                        player.leave()
                        player.preview(null)
                    }
                    showSettings = false
                    val loginViewModel: LoginViewModel = viewModel(
                        key = "login",
                        factory = simpleFactory { LoginViewModel(container.repository) },
                    )
                    LoginScreen(viewModel = loginViewModel)
                } else {
                    // Instantiate HomeViewModel once; Browse & Search ViewModels are created lazily on tab visit
                    // (eliminates concurrent startup API bursts and speeds up cold launch).
                    val homeViewModel: HomeViewModel = viewModel(
                        key = "home_${session.user.id}",
                        factory = simpleFactory { HomeViewModel(container.repository) },
                    )

                    val playerViewModel: PlayerViewModel = viewModel(
                        key = "player_${session.user.id}",
                        factory = simpleFactory { PlayerViewModel(container.repository) },
                    )

                    val watching = player.watching
                    val browsing = !watching
                    var stage by remember(session.user.id) { mutableStateOf(StageRequest(null, dim = true)) }
                    var picture by remember(session.user.id) { mutableStateOf<TwitchStream?>(null) }
                    var topShelf by remember { mutableStateOf(true) }
                    val overlayOpen = showSettings || showWebLogin || showUpdateDialog

                    LaunchedEffect(stage, watching) {
                        if (watching) return@LaunchedEffect
                        if (!stage.keepPicture) picture = stage.stream
                        player.preview(stage.stream)
                    }

                    Stage(player = player, artwork = if (watching) player.stream else picture)
                    StageShade(visible = browsing, dim = stage.dim)

                    val uiAlpha by animateFloatAsState(
                        targetValue = if (browsing) 1f else 0f,
                        animationSpec = tween(if (browsing) 450 else 380),
                        label = "ui",
                    )
                    val onStage: (StageRequest) -> Unit = { stage = it }
                    val onTopShelf: (Boolean) -> Unit = { topShelf = it }
                    val open: (TwitchStream) -> Unit = { player.watch(it) }

                    // Update/settings/login overlays return focus to the navigation
                    var overlayWasOpen by remember { mutableStateOf(false) }
                    LaunchedEffect(overlayOpen) {
                        if (overlayWasOpen && !overlayOpen) runCatching { navFocusRequester.requestFocus() }
                        overlayWasOpen = overlayOpen
                    }

                    BackHandler(enabled = browsing && selectedTab != TopTab.HOME) {
                        selectedTab = TopTab.HOME
                    }

                    // The shelves stay alive under the stream, so Back lands exactly where you left
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = uiAlpha
                                translationY = (1f - uiAlpha) * 40.dp.toPx()
                            },
                    ) {
                        when (selectedTab) {
                            TopTab.HOME -> HomeScreen(
                                viewModel = homeViewModel,
                                active = browsing,
                                mayTakeFocus = browsing && !overlayOpen,
                                contentFocusRequester = homeContentFocus,
                                navFocusRequester = navFocusRequester,
                                onStage = onStage,
                                onTopShelf = onTopShelf,
                                onStreamSelected = open,
                                onNavigateToBrowse = { selectedTab = TopTab.BROWSE },
                            )

                            TopTab.BROWSE -> {
                                val browseViewModel: BrowseViewModel = viewModel(
                                    key = "browse_${session.user.id}",
                                    factory = simpleFactory { BrowseViewModel(container.repository) },
                                )
                                BrowseScreen(
                                    viewModel = browseViewModel,
                                    active = browsing,
                                    contentFocusRequester = browseContentFocus,
                                    navFocusRequester = navFocusRequester,
                                    onStage = onStage,
                                    onTopShelf = onTopShelf,
                                    onStreamSelected = open,
                                )
                            }

                            TopTab.SEARCH -> {
                                val searchViewModel: SearchViewModel = viewModel(
                                    key = "search_${session.user.id}",
                                    factory = simpleFactory { SearchViewModel(container.repository) },
                                )
                                SearchScreen(
                                    viewModel = searchViewModel,
                                    active = browsing,
                                    contentFocusRequester = searchContentFocus,
                                    navFocusRequester = navFocusRequester,
                                    onStage = onStage,
                                    onTopShelf = onTopShelf,
                                    onStreamSelected = open,
                                )
                            }
                        }

                        val navAlpha by animateFloatAsState(if (topShelf) 1f else 0f, tween(300), label = "nav")
                        TopNavBar(
                            selectedTab = selectedTab,
                            user = session.user,
                            updateAvailableVersion = availableRelease?.tagName,
                            navFocusRequester = navFocusRequester,
                            contentFocusRequester = activeContentFocus,
                            onSelectTab = { tab ->
                                if (tab == selectedTab && tab == TopTab.HOME) homeViewModel.refresh(silent = true)
                                selectedTab = tab
                            },
                            onUpdateClick = {
                                if (availableRelease != null) {
                                    showUpdateDialog = true
                                }
                            },
                            onSettingsClick = { showSettings = true },
                            enabled = topShelf && browsing,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .graphicsLayer { alpha = navAlpha },
                        )
                    }

                    if (watching) {
                        PlayerScreen(
                            viewModel = playerViewModel,
                            player = player,
                            onBack = {
                                player.leave()
                                homeViewModel.refresh(silent = true)
                                runCatching { activeContentFocus.requestFocus() }
                            },
                        )
                    } else {
                        BackHandler(enabled = overlayOpen) {
                            when {
                                showWebLogin -> showWebLogin = false
                                showUpdateDialog -> showUpdateDialog = false
                                else -> showSettings = false
                            }
                        }

                        if (showSettings) {
                            SettingsOverlay(
                                user = session.user,
                                preferences = preferences,
                                hasWebSession = !webAuthToken.isNullOrBlank(),
                                updateStatusLabel = updateStatusLabel,
                                onSelectQuality = { quality ->
                                    coroutineScope.launch { container.repository.setQualityPreference(quality) }
                                },
                                onToggleLowLatency = { enabled ->
                                    coroutineScope.launch { container.repository.setLowLatencyEnabled(enabled) }
                                },
                                onToggleLivePreview = { enabled ->
                                    coroutineScope.launch { container.repository.setLivePreviewEnabled(enabled) }
                                },
                                onWebSessionClick = {
                                    if (!webAuthToken.isNullOrBlank()) {
                                        coroutineScope.launch { container.repository.clearWebAuthToken() }
                                    } else {
                                        showSettings = false
                                        showWebLogin = true
                                    }
                                },
                                onCheckUpdates = { checkForUpdates(openDialogIfFound = true) },
                                onLogout = {
                                    showSettings = false
                                    coroutineScope.launch { container.repository.logout() }
                                },
                                onDismiss = { showSettings = false },
                            )
                        }

                        if (showWebLogin) {
                            WebLoginOverlay(
                                onTokenCaptured = { token ->
                                    showWebLogin = false
                                    coroutineScope.launch {
                                        container.repository.saveWebAuthToken(token)
                                    }
                                },
                                onDismiss = { showWebLogin = false },
                            )
                        }

                        val releaseToShow = availableRelease
                        if (showUpdateDialog && releaseToShow != null) {
                            UpdateOverlay(
                                release = releaseToShow,
                                updater = container.appUpdater,
                                onDismiss = { showUpdateDialog = false },
                            )
                        }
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
