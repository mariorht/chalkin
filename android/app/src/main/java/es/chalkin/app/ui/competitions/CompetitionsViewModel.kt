package es.chalkin.app.ui.competitions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.CompetitionDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CompetitionsUiState(
    val loading: Boolean = true,
    val items: List<CompetitionDto> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class CompetitionsViewModel @Inject constructor(
    private val api: ChalkinApi,
) : ViewModel() {
    private val _ui = MutableStateFlow(CompetitionsUiState())
    val ui = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(loading = true, error = null)
            try {
                val items = api.competitions()
                _ui.value = CompetitionsUiState(loading = false, items = items)
            } catch (error: Exception) {
                _ui.value = _ui.value.copy(
                    loading = false,
                    error = "No se pudieron cargar las ligas",
                )
            }
        }
    }
}
