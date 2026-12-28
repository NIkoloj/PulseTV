package com.pulsetv.twitch.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.FollowedChannel
import com.pulsetv.twitch.domain.model.RecommendedStream
import com.pulsetv.twitch.domain.model.TwitchStream
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val liveStreams: List<TwitchStream> = emptyList(),
    val frequentAndRecommended: List<RecommendedStream> = emptyList(),
    val offlineChannels: List<FollowedChannel> = emptyList(),
    val heroStream: TwitchStream? = null,
    val error: String? = null,
    val statusNotice: String? = null,
)

class HomeViewModel(
    private val repository: TwitchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var heroDebounceJob: Job? = null
    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh(silent: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (!silent) {
                _uiState.update {
                    it.copy(
                        isLoading = it.liveStreams.isEmpty() && it.frequentAndRecommended.isEmpty(),
                        error = null,
                    )
                }
            }
            try {
                val feed = repository.loadFollowingFeed()
                _uiState.update { current ->
                    val allLive = feed.liveStreams + feed.frequentAndRecommended.map { it.stream }
                    val preservedHero = current.heroStream?.let { prev ->
                        allLive.firstOrNull { it.userId == prev.userId }
                    } ?: allLive.firstOrNull()

                    current.copy(
                        isLoading = false,
                        liveStreams = feed.liveStreams,
                        frequentAndRecommended = feed.frequentAndRecommended,
                        offlineChannels = feed.offlineChannels,
                        heroStream = preservedHero,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Не удалось загрузить каналы",
                    )
                }
            }
        }
    }

    fun onStreamFocused(stream: TwitchStream) {
        if (_uiState.value.heroStream?.id == stream.id) return
        heroDebounceJob?.cancel()
        heroDebounceJob = viewModelScope.launch {
            delay(160L)
            _uiState.update { it.copy(heroStream = stream) }
        }
    }

    fun onOfflineChannelClicked(channel: FollowedChannel) {
        _uiState.update {
            it.copy(statusNotice = "${channel.broadcasterName} сейчас не в эфире")
        }
        viewModelScope.launch {
            delay(2_600L)
            _uiState.update { it.copy(statusNotice = null) }
        }
    }
}
