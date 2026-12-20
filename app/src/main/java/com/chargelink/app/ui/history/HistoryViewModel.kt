package com.chargelink.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chargelink.app.AppContainer
import com.chargelink.app.domain.model.ChargingSession
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryStats(
    val totalSessions: Int = 0,
    val totalChargingMinutes: Long = 0,
    val avgChargingMinutes: Long = 0
)

class HistoryViewModel(
    container: AppContainer
) : ViewModel() {

    private val chargingRepository = container.chargingRepository

    val sessions: StateFlow<List<ChargingSession>> = chargingRepository.sessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val stats: StateFlow<HistoryStats> = sessions.map { list ->
        val completed = list.filter { it.durationMillis != null }
        val totalMillis = completed.sumOf { it.durationMillis!! }
        HistoryStats(
            totalSessions = list.size,
            totalChargingMinutes = totalMillis / 60_000,
            avgChargingMinutes = if (completed.isEmpty()) 0 else totalMillis / completed.size / 60_000
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryStats()
    )

    fun deleteSession(session: ChargingSession) {
        viewModelScope.launch {
            chargingRepository.deleteSession(session)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            chargingRepository.clearHistory()
        }
    }
}
