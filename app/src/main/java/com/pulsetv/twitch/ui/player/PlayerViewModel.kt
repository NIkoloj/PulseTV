package com.pulsetv.twitch.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.PlayerPreferences
import com.pulsetv.twitch.domain.model.ResolvedStream
import com.pulsetv.twitch.domain.model.TwitchStream
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    val stream: TwitchStream,
    val resolved: ResolvedStream? = null,
    val isResolving: Boolean = true,
    val error: String? = null,
)

class PlayerViewModel(
    initialStream: TwitchStream,
    private val repository: TwitchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState(stream = initialStream))
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val liveFollowedStreams: StateFlow<List<TwitchStream>> = repository.liveFollowedCache

    val pinnedLogins: StateFlow<Set<String>> = repository.pinnedLoginsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptySet(),
        )

    val preferences: StateFlow<PlayerPreferences> = repository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = PlayerPreferences(),
        )

    private var resolveJob: Job? = null

    init {
        resolveCurrentStream()
    }

    fun togglePinCurrentStream() {
        val current = _uiState.value.stream
        viewModelScope.launch {
            runCatching { repository.togglePinChannel(current) }
        }
    }

    fun switchToStream(stream: TwitchStream) {
        if (_uiState.value.stream.userLogin.equals(stream.userLogin, ignoreCase = true) &&
            _uiState.value.resolved != null &&
            _uiState.value.error == null
        ) {
            return
        }
        _uiState.value = PlayerUiState(
            stream = stream,
            resolved = null,
            isResolving = true,
            error = null,
        )
        resolveCurrentStream()
    }

    fun reload() {
        _uiState.update { it.copy(resolved = null, isResolving = true, error = null) }
        resolveCurrentStream()
    }

    private fun resolveCurrentStream() {
        resolveJob?.cancel()
        val target = _uiState.value.stream
        resolveJob = viewModelScope.launch {
            runCatching { repository.recordChannelWatch(target) }
            try {
                val resolved = repository.resolveLiveStream(target.userLogin)
                _uiState.update {
                    it.copy(
                        resolved = resolved,
                        isResolving = false,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isResolving = false,
                        error = e.message ?: "Не удалось загрузить видеопоток",
                    )
                }
            }
        }
    }
}
