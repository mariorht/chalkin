package es.chalkin.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.local.LocalStats
import java.time.Year
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StatsUiState(
    val year: Int = Year.now().value,
    val stats: LocalStats = LocalStats(),
    val loading: Boolean = true,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val sessions: SessionRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(StatsUiState())
    val ui = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(loading = true)
            val stats = sessions.statsForYear(_ui.value.year)
            _ui.value = _ui.value.copy(stats = stats, loading = false)
        }
    }
}
