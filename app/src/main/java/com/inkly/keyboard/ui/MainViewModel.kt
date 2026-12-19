package com.inkly.keyboard.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inkly.keyboard.InklyApp
import com.inkly.keyboard.data.SessionEntity
import com.inkly.keyboard.data.Totals
import com.inkly.keyboard.data.WordEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

enum class Period { TODAY, WEEK, ALL }

data class DayBar(val date: LocalDate, val chars: Long)

data class StatsUiState(
    val totals: Totals = Totals(0, 0, 0, 0, 0),
    val bestWpm: Double? = null,
    val lastWeek: List<DayBar> = emptyList(),
    val topWords: List<WordEntity> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as InklyApp
    private val repo = app.repository

    private val _period = MutableStateFlow(Period.WEEK)
    val period: StateFlow<Period> = _period.asStateFlow()

    private val _statsEnabled = MutableStateFlow(app.prefs.statsEnabled)
    val statsEnabled: StateFlow<Boolean> = _statsEnabled.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val stats: StateFlow<StatsUiState> = _period.flatMapLatest { period ->
        val since = since(period)
        combine(
            repo.totals(since),
            repo.bestWpm(since),
            repo.sessionsSince(startOfDay(6)).map(::groupByDay),
            repo.topWords(TOP_WORDS),
        ) { totals, best, week, words -> StatsUiState(totals, best, week, words) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun setPeriod(period: Period) {
        _period.value = period
    }

    fun setStatsEnabled(enabled: Boolean) {
        app.prefs.statsEnabled = enabled
        _statsEnabled.value = enabled
    }

    fun deleteAll() {
        viewModelScope.launch { repo.deleteAll() }
    }

    private fun since(period: Period): Long = when (period) {
        Period.TODAY -> startOfDay(0)
        Period.WEEK -> startOfDay(6)
        Period.ALL -> 0L
    }

    private fun startOfDay(daysAgo: Long): Long =
        LocalDate.now().minusDays(daysAgo).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun groupByDay(sessions: List<SessionEntity>): List<DayBar> {
        val zone = ZoneId.systemDefault()
        val byDay = sessions.groupBy {
            java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()
        }
        val today = LocalDate.now()
        return (6L downTo 0L).map { ago ->
            val day = today.minusDays(ago)
            DayBar(day, byDay[day].orEmpty().sumOf { it.chars.toLong() })
        }
    }

    private companion object {
        const val TOP_WORDS = 20
    }
}
