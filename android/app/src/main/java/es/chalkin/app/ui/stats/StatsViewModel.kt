package es.chalkin.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.StatsDto
import es.chalkin.app.data.remote.YearlyStatsDto
import java.time.Year
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class StatsTab { TOTAL, YEAR, FRIENDS }

data class StatsUiState(
    val tab: StatsTab = StatsTab.TOTAL,
    val loading: Boolean = true,
    val stats: StatsDto? = null,
    val yearly: YearlyStatsDto? = null,
    val localSessions: Int = 0,
    val localBlocks: Int = 0,
    val error: String? = null,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val api: ChalkinApi,
    private val sessions: SessionRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(StatsUiState())
    val ui = _ui.asStateFlow()

    init {
        refresh()
    }

    fun selectTab(tab: StatsTab) {
        _ui.value = _ui.value.copy(tab = tab)
        if (tab == StatsTab.FRIENDS) return
        if (tab == StatsTab.TOTAL && _ui.value.stats == null) refresh()
        if (tab == StatsTab.YEAR && _ui.value.yearly == null) refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val year = Year.now().value
            val localSessions = sessions.statsForYear(year)
            _ui.value = _ui.value.copy(
                loading = true,
                localSessions = localSessions.sessions,
                localBlocks = localSessions.blocks,
            )
            try {
                val stats = api.stats()
                val yearly = api.yearlyStats()
                _ui.value = _ui.value.copy(
                    loading = false,
                    stats = stats,
                    yearly = yearly,
                    error = null,
                )
            } catch (error: Exception) {
                _ui.value = _ui.value.copy(
                    loading = false,
                    error = "Sin conexión: mostrando datos locales.",
                )
            }
        }
    }
}
