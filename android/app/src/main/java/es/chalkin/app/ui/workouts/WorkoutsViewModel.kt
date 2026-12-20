package es.chalkin.app.ui.workouts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.WorkoutRepository
import es.chalkin.app.data.local.WorkoutEntity
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StartWorkoutRequest(
    val workoutId: Int,
    val sessionLocalId: Long,
    val standalone: Boolean,
)

@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val repository: WorkoutRepository,
    private val sessions: SessionRepository,
) : ViewModel() {
    val workouts: StateFlow<List<WorkoutEntity>> = repository.workouts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _started = MutableStateFlow<StartWorkoutRequest?>(null)
    val started: StateFlow<StartWorkoutRequest?> = _started.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = repository.refresh()
            if (result.isFailure) {
                // Offline is fine as long as the local cache can be used.
                if (!repository.hasLocalWorkouts()) {
                    _error.value = result.exceptionOrNull()?.message
                        ?: "No se pudieron cargar los entrenamientos."
                }
            } else {
                _error.value = null
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun blockCount(workout: WorkoutEntity): Int = repository.blocks(workout).size

    fun blocks(workout: WorkoutEntity): List<es.chalkin.app.data.remote.WorkoutBlockDto> =
        repository.blocks(workout)

    fun consumeStarted() {
        _started.value = null
    }

    fun start(workout: WorkoutEntity, sessionLocalId: Long? = null) {
        viewModelScope.launch {
            if (sessionLocalId != null) {
                _started.value = StartWorkoutRequest(workout.id, sessionLocalId, false)
                return@launch
            }
            // If there is already an active session (gym or home), attach the
            // workout to it instead of opening a second one.
            val active = sessions.activeSession()?.session?.localId
            if (active != null) {
                _started.value = StartWorkoutRequest(workout.id, active, false)
                return@launch
            }
            val localId = sessions.startSession(
                gymId = null,
                activityType = "home",
                title = workout.name,
                subtitle = "Entrenamiento de fingerboard",
            )
            _started.value = StartWorkoutRequest(workout.id, localId, true)
        }
    }

    fun duplicate(workout: WorkoutEntity) {
        viewModelScope.launch {
            repository.duplicate(workout.id)
                .onFailure { _error.value = it.message ?: "No se pudo duplicar." }
        }
    }

    fun archive(workout: WorkoutEntity) {
        viewModelScope.launch {
            repository.archive(workout.id)
                .onFailure { _error.value = it.message ?: "No se pudo archivar." }
        }
    }
}
