package es.chalkin.app.ui.workouts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.WorkoutRepository
import es.chalkin.app.workout.WorkoutTimerManager
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class WorkoutTimerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: WorkoutRepository,
    private val manager: WorkoutTimerManager,
) : ViewModel() {
    private val workoutId: Int = savedStateHandle.get<Int>("workoutId") ?: -1
    private val sessionLocalId: Long = savedStateHandle.get<Long>("sessionLocalId") ?: 0L
    private val standalone: Boolean = savedStateHandle.get<Boolean>("standalone") ?: false

    val state: StateFlow<es.chalkin.app.workout.WorkoutTimerState> = manager.state
    val senseForce: StateFlow<Double> = manager.senseForce

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            val current = manager.state.value
            val sameRun = current.workout?.id == workoutId &&
                current.sessionLocalId == sessionLocalId &&
                !current.finished &&
                !current.aborted
            if (sameRun) return@launch

            val workout = repository.dto(workoutId)
            if (workout == null) {
                _error.value = "No se pudo cargar el entrenamiento."
                return@launch
            }
            manager.start(workout, sessionLocalId, standalone)
        }
    }

    fun toggle() = manager.toggle()
    fun skip() = manager.skip()
    fun skipBlock() = manager.skipBlock()
    fun finish(aborted: Boolean = false) = manager.finish(aborted)
    fun dismissSummary() = manager.dismissSummary()
}
