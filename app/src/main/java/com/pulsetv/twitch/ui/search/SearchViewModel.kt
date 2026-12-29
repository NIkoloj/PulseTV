package com.pulsetv.twitch.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.SearchChannelResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<SearchChannelResult> = emptyList(),
    val error: String? = null,
    val notice: String? = null,
)

class SearchViewModel(
    private val repository: TwitchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChanged(newQuery: String) {
        _uiState.update { it.copy(query = newQuery, error = null) }
        searchJob?.cancel()

        val trimmed = newQuery.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(isSearching = false, results = emptyList()) }
            return
        }

        searchJob = viewModelScope.launch {
            delay(320L)
            _uiState.update { it.copy(isSearching = true, error = null) }
            try {
                val found = repository.searchChannels(trimmed)
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        results = found,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        error = e.message ?: "Ошибка поиска",
                    )
                }
            }
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        _uiState.update { SearchUiState() }
    }

    fun showOfflineNotice(channelName: String) {
        _uiState.update { it.copy(notice = "$channelName сейчас не в эфире") }
        viewModelScope.launch {
            delay(2_400L)
            _uiState.update { it.copy(notice = null) }
        }
    }
}
