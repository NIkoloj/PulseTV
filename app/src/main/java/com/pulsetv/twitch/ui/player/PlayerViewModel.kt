package com.pulsetv.twitch.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.TwitchStream
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Playback itself lives in [com.pulsetv.twitch.ui.stage.StagePlayer]; this holds what surrounds it. */
class PlayerViewModel(
    private val repository: TwitchRepository,
) : ViewModel() {

    val liveChannels: StateFlow<List<TwitchStream>> = repository.liveFollowedCache

    val pinnedLogins: StateFlow<Set<String>> = repository.pinnedLoginsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptySet(),
        )

    fun togglePin(stream: TwitchStream) {
        viewModelScope.launch {
            runCatching { repository.togglePinChannel(stream) }
        }
    }
}

/** Neighbour of [current] in [channels] for ←/→, wrapping around; null when there is nowhere to go. */
internal fun neighbourChannel(
    channels: List<TwitchStream>,
    current: TwitchStream?,
    step: Int,
): TwitchStream? {
    if (channels.isEmpty()) return null
    val index = channels.indexOfFirst { it.userLogin.equals(current?.userLogin, ignoreCase = true) }
    val target = when {
        index < 0 -> if (step > 0) channels.first() else channels.last()
        else -> channels[(index + step).mod(channels.size)]
    }
    return target.takeUnless { it.userLogin.equals(current?.userLogin, ignoreCase = true) }
}
