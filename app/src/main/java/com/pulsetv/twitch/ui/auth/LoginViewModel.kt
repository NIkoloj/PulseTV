package com.pulsetv.twitch.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetv.twitch.data.auth.DevicePollResult
import com.pulsetv.twitch.data.repository.TwitchRepository
import com.pulsetv.twitch.domain.model.DeviceCodeInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LoginUiState(
    val missingClientId: Boolean = false,
    val loading: Boolean = false,
    val deviceCode: DeviceCodeInfo? = null,
    val remainingSeconds: Int = 0,
    val statusText: String = "",
    val error: String? = null,
)

class LoginViewModel(
    private val repository: TwitchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(missingClientId = !repository.hasClientId)
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    private var timerJob: Job? = null

    init {
        if (repository.hasClientId) {
            startDeviceAuth()
        }
    }

    fun startDeviceAuth() {
        if (!repository.hasClientId) {
            _uiState.update { it.copy(missingClientId = true, loading = false) }
            return
        }

        pollJob?.cancel()
        timerJob?.cancel()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    loading = true,
                    error = null,
                    statusText = "Запрашиваем код авторизации Twitch…",
                )
            }
            try {
                val info = repository.requestDeviceCode()
                _uiState.update {
                    it.copy(
                        loading = false,
                        deviceCode = info,
                        remainingSeconds = info.expiresInSeconds,
                        statusText = "Ожидаем подтверждение входа на телефоне или ПК…",
                        error = null,
                    )
                }
                startCountdown(info.expiresInSeconds)
                startPolling(info)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = e.message ?: "Не удалось подключиться к Twitch",
                        statusText = "",
                    )
                }
            }
        }
    }

    private fun startCountdown(totalSeconds: Int) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (isActive && remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _uiState.update { it.copy(remainingSeconds = remaining) }
            }
        }
    }

    private fun startPolling(info: DeviceCodeInfo) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var intervalSec = info.intervalSeconds.coerceAtLeast(3)
            while (isActive) {
                delay(intervalSec * 1_000L)
                when (val result = runCatching { repository.pollDeviceLogin(info.deviceCode) }.getOrElse {
                    DevicePollResult.Error(it.message ?: "Ошибка сети")
                }) {
                    is DevicePollResult.Pending -> Unit
                    is DevicePollResult.SlowDown -> intervalSec = (intervalSec + 2).coerceAtMost(15)
                    is DevicePollResult.Authorized -> {
                        _uiState.update { it.copy(statusText = "Вход выполнен! Загружаем каналы…") }
                        break
                    }
                    is DevicePollResult.Expired -> {
                        _uiState.update {
                            it.copy(
                                error = "Срок действия кода истёк. Нажмите «Обновить код».",
                                statusText = "",
                            )
                        }
                        break
                    }
                    is DevicePollResult.Error -> {
                        _uiState.update {
                            it.copy(
                                error = result.message,
                                statusText = "",
                            )
                        }
                        break
                    }
                }
            }
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        timerJob?.cancel()
        super.onCleared()
    }
}
