package es.chalkin.app.ui.competitions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.CompetitionDto
import es.chalkin.app.data.remote.CompetitionLeaderboardDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CompetitionDetailUiState(
    val loading: Boolean = true,
    val data: CompetitionLeaderboardDto? = null,
    val competition: CompetitionDto? = null,
    val restricted: Boolean = false,
    val week: Int = 0,
    val error: String? = null,
)

@HiltViewModel
class CompetitionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val api: ChalkinApi,
) : ViewModel() {
    private val competitionId: Int = savedStateHandle.get<Int>("competitionId") ?: 0
    private val _ui = MutableStateFlow(CompetitionDetailUiState())
    val ui = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val competition = runCatching { api.competition(competitionId) }.getOrNull()
            if (competition == null) {
                _ui.value = CompetitionDetailUiState(
                    loading = false,
                    error = "No se pudo cargar la liga.",
                )
                return@launch
            }
            val leaderboard = runCatching {
                api.competitionLeaderboard(competitionId)
            }.getOrNull()
            _ui.value = CompetitionDetailUiState(
                loading = false,
                competition = competition,
                data = leaderboard ?: CompetitionLeaderboardDto(
                    competitionId = competition.id,
                    competitionName = competition.name,
                    gymName = competition.gymName,
                    status = competition.status,
                    weeks = emptyList(),
                    weekly = emptyList(),
                    total = emptyList(),
                ),
                restricted = leaderboard == null,
            )
        }
    }

    fun selectWeek(week: Int) {
        _ui.value = _ui.value.copy(week = week)
    }
}
