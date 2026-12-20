package es.chalkin.app.ui.workouts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.WorkoutRepository
import es.chalkin.app.data.local.WorkoutEntity
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class WorkoutPickerViewModel @Inject constructor(
    private val repository: WorkoutRepository,
) : ViewModel() {
    val workouts: StateFlow<List<WorkoutEntity>> = repository.workouts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.refresh()
            if (result.isFailure && !repository.hasLocalWorkouts()) {
                _error.value = result.exceptionOrNull()?.message
                    ?: "No se pudieron cargar los entrenamientos."
            }
        }
    }

    fun blockCount(workout: WorkoutEntity): Int = repository.blocks(workout).size
}
