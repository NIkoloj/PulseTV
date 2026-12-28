package com.pulsetv.twitch.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.TwitchGame
import com.pulsetv.twitch.domain.model.TwitchStream
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowseUiState(
    val isLoading: Boolean = true,
    val isStreamsLoading: Boolean = false,
    val topGames: List<TwitchGame> = emptyList(),
    val selectedGame: TwitchGame? = null,
    val streams: List<TwitchStream> = emptyList(),
    val heroStream: TwitchStream? = null,
    val error: String? = null,
)

class BrowseViewModel(
    private val repository: TwitchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    private var heroDebounceJob: Job? = null
    private var streamsJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.streams.isEmpty(), error = null) }
            try {
                coroutineScope {
                    val gamesDeferred = async { repository.loadTopGames() }
                    val selectedId = _uiState.value.selectedGame?.id
                    val streamsDeferred = async { repository.loadTopStreams(gameId = selectedId) }

                    val games = gamesDeferred.await()
                    val streams = streamsDeferred.await()

                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            isStreamsLoading = false,
                            topGames = games,
                            streams = streams,
                            heroStream = streams.firstOrNull(),
                            error = null,
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isStreamsLoading = false,
                        error = e.message ?: "Не удалось загрузить обзор Twitch",
                    )
                }
            }
        }
    }

    fun selectGame(game: TwitchGame?) {
        val nextGame = if (game?.id == _uiState.value.selectedGame?.id) null else game
        _uiState.update { it.copy(selectedGame = nextGame, isStreamsLoading = true, error = null) }
        streamsJob?.cancel()
        streamsJob = viewModelScope.launch {
            try {
                val streams = repository.loadTopStreams(gameId = nextGame?.id)
                _uiState.update {
                    it.copy(
                        isStreamsLoading = false,
                        streams = streams,
                        heroStream = streams.firstOrNull() ?: it.heroStream,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isStreamsLoading = false,
                        error = e.message ?: "Ошибка загрузки стримов категории",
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
}
