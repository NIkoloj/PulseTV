package com.pulsetv.twitch.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.TwitchGame
import com.pulsetv.twitch.domain.model.TwitchStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowseUiState(
    val isLoading: Boolean = true,
    val games: List<TwitchGame> = emptyList(),
    /** null is «all streams». */
    val selectedGame: TwitchGame? = null,
    val streams: List<TwitchStream> = emptyList(),
    val streamsLoading: Boolean = true,
    val stageStream: TwitchStream? = null,
    /** True while a poster (not a stream) has focus: the caption is about the category. */
    val onPosters: Boolean = true,
    val error: String? = null,
)

/** Focusing a poster is enough: its streams load underneath and the top one goes on the stage. */
class BrowseViewModel(
    private val repository: TwitchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    private class Cached(val streams: List<TwitchStream>, val atMs: Long)

    private val cache = HashMap<String, Cached>()
    private var focusJob: Job? = null
    private var streamsJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        cache.clear()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.games.isEmpty(), error = null) }
            try {
                val games = repository.loadTopGames()
                _uiState.update { it.copy(isLoading = false, games = games) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Нет ответа от Twitch") }
            }
        }
        loadStreams(_uiState.value.selectedGame, dwellMs = 0L)
    }

    fun onGameFocused(game: TwitchGame?) {
        focusJob?.cancel()
        val current = _uiState.value
        if (game?.id == current.selectedGame?.id) {
            _uiState.update {
                it.copy(onPosters = true, stageStream = it.streams.firstOrNull() ?: it.stageStream)
            }
            return
        }
        _uiState.update {
            it.copy(onPosters = true, selectedGame = game, streams = emptyList(), streamsLoading = true)
        }
        loadStreams(game, dwellMs = 350L)
    }

    fun onStreamFocused(stream: TwitchStream) {
        focusJob?.cancel()
        focusJob = viewModelScope.launch {
            delay(140L)
            _uiState.update { it.copy(stageStream = stream, onPosters = false) }
        }
    }

    private fun loadStreams(game: TwitchGame?, dwellMs: Long) {
        streamsJob?.cancel()
        val key = game?.id.orEmpty()
        val cached = cache[key]?.takeIf { System.currentTimeMillis() - it.atMs < CACHE_MS }
        if (cached != null) {
            show(game, cached.streams)
            return
        }
        streamsJob = viewModelScope.launch {
            delay(dwellMs)
            try {
                val streams = repository.loadTopStreams(gameId = game?.id)
                cache[key] = Cached(streams, System.currentTimeMillis())
                show(game, streams)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update { it.copy(streamsLoading = false, error = e.message ?: "Нет ответа от Twitch") }
            }
        }
    }

    private fun show(game: TwitchGame?, streams: List<TwitchStream>) = _uiState.update {
        if (it.selectedGame?.id != game?.id) return@update it
        it.copy(
            streams = streams,
            streamsLoading = false,
            error = null,
            stageStream = if (it.onPosters) streams.firstOrNull() ?: it.stageStream else it.stageStream,
        )
    }

    private companion object {
        const val CACHE_MS = 120_000L
    }
}
