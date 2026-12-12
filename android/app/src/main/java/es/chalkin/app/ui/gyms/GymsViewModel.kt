package es.chalkin.app.ui.gyms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.apiMessage
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.GymVerificationDto
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.GymBoardEntity
import es.chalkin.app.data.local.GymEntity
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class GymsViewModel @Inject constructor(
    private val catalog: CatalogRepository,
    private val sessions: SessionRepository,
    private val api: ChalkinApi,
) : ViewModel() {
    private val _startedSession = MutableStateFlow<Long?>(null)
    val startedSession = _startedSession.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin = _isAdmin.asStateFlow()

    private val _updatingGymId = MutableStateFlow<Int?>(null)
    val updatingGymId = _updatingGymId.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    init {
        viewModelScope.launch {
            _isAdmin.value = runCatching { api.adminMe() }.isSuccess
        }
    }

    val gyms: StateFlow<List<GymEntity>> = catalog.gyms.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun grades(gymId: Int): Flow<List<GradeEntity>> = catalog.grades(gymId).map { grades ->
        // The gym list shows the boulder scale only; rope and board scales are
        // visible in the gym detail/editor and in their own activity pickers.
        grades.filter { (it.discipline.ifBlank { "boulder" }) == "boulder" }
    }

    fun boards(gymId: Int): Flow<List<GymBoardEntity>> = catalog.boards(gymId)

    fun refresh() {
        viewModelScope.launch { catalog.refresh() }
    }

    fun startSession(gymId: Int) {
        viewModelScope.launch {
            _startedSession.value = sessions.startSession(gymId, "gym")
        }
    }

    fun toggleVerification(gym: GymEntity) {
        if (_updatingGymId.value != null) return
        _updatingGymId.value = gym.id
        viewModelScope.launch {
            runCatching {
                api.setGymVerification(gym.id, GymVerificationDto(!gym.isVerified))
            }.onSuccess {
                catalog.refresh()
            }.onFailure {
                _error.value = it.apiMessage("No se pudo cambiar la verificación.")
            }
            _updatingGymId.value = null
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun consumeStartedSession() {
        _startedSession.value = null
    }
}
