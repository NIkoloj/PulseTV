package com.pulsetv.twitch.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.ChannelFeedItem
import com.pulsetv.twitch.domain.model.FollowedChannel
import com.pulsetv.twitch.domain.model.TwitchStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val myLiveChannels: List<ChannelFeedItem> = emptyList(),
    val recommendedStreams: List<TwitchStream> = emptyList(),
    val offlineChannels: List<FollowedChannel> = emptyList(),
    /** Stream on the stage: the last focused one. */
    val stageStream: TwitchStream? = null,
    /** Set while an offline channel has focus; the stage dims and shows its name instead. */
    val offlineFocus: FollowedChannel? = null,
    val error: String? = null,
    val statusNotice: String? = null,
) {
    val hasLive: Boolean get() = myLiveChannels.isNotEmpty() || recommendedStreams.isNotEmpty()
}

class HomeViewModel(
    private val repository: TwitchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var focusJob: Job? = null
    private var loadJob: Job? = null
    private var noticeJob: Job? = null

    init {
        refresh()
    }

    fun refresh(silent: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLoading = !it.hasLive, error = null) }
            }
            try {
                val feed = repository.loadFollowingFeed()
                _uiState.update { current ->
                    val allLive = feed.myLiveChannels.map { it.stream } + feed.recommendedStreams
                    current.copy(
                        isLoading = false,
                        myLiveChannels = feed.myLiveChannels,
                        recommendedStreams = feed.recommendedStreams,
                        offlineChannels = feed.offlineChannels,
                        stageStream = allLive.firstOrNull { it.userId == current.stageStream?.userId }
                            ?: allLive.firstOrNull(),
                        error = null,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = e.message ?: "Не удалось загрузить каналы")
                }
            }
        }
    }

    fun onStreamFocused(stream: TwitchStream) = onFocus {
        it.copy(stageStream = stream, offlineFocus = null)
    }

    fun onOfflineFocused(channel: FollowedChannel) = onFocus {
        it.copy(offlineFocus = channel)
    }

    // Skips the tiles the user only flies over
    private fun onFocus(change: (HomeUiState) -> HomeUiState) {
        focusJob?.cancel()
        focusJob = viewModelScope.launch {
            delay(140L)
            _uiState.update(change)
        }
    }

    fun togglePin(stream: TwitchStream) {
        viewModelScope.launch {
            val pinned = runCatching { repository.togglePinChannel(stream) }.getOrNull() ?: return@launch
            showNotice(if (pinned) "${stream.userName}: закреплён" else "${stream.userName}: откреплён")
            refresh(silent = true)
        }
    }

    fun onOfflineChannelClicked(channel: FollowedChannel) =
        showNotice("${channel.broadcasterName} сейчас не в эфире")

    private fun showNotice(text: String) {
        noticeJob?.cancel()
        noticeJob = viewModelScope.launch {
            _uiState.update { it.copy(statusNotice = text) }
            delay(2_600L)
            _uiState.update { it.copy(statusNotice = null) }
        }
    }
}
