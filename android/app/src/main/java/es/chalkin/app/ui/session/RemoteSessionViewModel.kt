package es.chalkin.app.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.GradeDto
import es.chalkin.app.data.remote.SessionDetailDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RemoteSessionUiState(
    val loading: Boolean = true,
    val session: SessionDetailDto? = null,
    val grades: List<GradeDto> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class RemoteSessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val api: ChalkinApi,
) : ViewModel() {
    private val sessionId: Int = savedStateHandle.get<Int>("sessionId") ?: 0
    private val _ui = MutableStateFlow(RemoteSessionUiState())
    val ui = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching {
                val session = api.session(sessionId)
                val grades = session.gymId?.let {
                    runCatching { api.gym(it).grades }.getOrDefault(emptyList())
                } ?: emptyList()
                session to grades
            }.onSuccess { (session, grades) ->
                _ui.value = RemoteSessionUiState(
                    loading = false,
                    session = session,
                    grades = grades,
                )
            }.onFailure {
                _ui.value = RemoteSessionUiState(
                    loading = false,
                    error = "No se pudo cargar la sesión.",
                )
            }
        }
    }
}
