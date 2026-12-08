package es.chalkin.app.ui.workouts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.WorkoutRepository
import es.chalkin.app.data.remote.WorkoutBlockCreateDto
import es.chalkin.app.data.remote.WorkoutCreateDto
import es.chalkin.app.data.remote.WorkoutDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WorkoutBlockDraft(
    val id: Int? = null,
    val name: String = "",
    val exerciseType: String = "fingerboard",
    val notes: String = "",
    val edgeDepthMm: Int? = 20,
    val hand: String? = "both",
    val grip: String? = "half_crimp",
    val addedWeightKg: Double? = null,
    val bodyWeightKg: Double? = null,
    val sets: Int = 1,
    val reps: Int = 6,
    val workSeconds: Int = 10,
    val restSeconds: Int = 20,
    val setRestSeconds: Int = 0,
    val restAfterSeconds: Int = 0,
)

data class WorkoutEditUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val isSystem: Boolean = false,
    val name: String = "",
    val description: String = "",
    val prepSeconds: Int = 10,
    val blocks: List<WorkoutBlockDraft> = emptyList(),
    val saving: Boolean = false,
    val duplicatedId: Int? = null,
    val error: String? = null,
    val saved: Boolean = false,
)

@HiltViewModel
class WorkoutEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: WorkoutRepository,
) : ViewModel() {
    private val workoutId: Int = savedStateHandle.get<Int>("workoutId") ?: -1
    private val _ui = MutableStateFlow(
        WorkoutEditUiState(
            isNew = workoutId <= 0,
            blocks = if (workoutId <= 0) listOf(WorkoutBlockDraft()) else emptyList(),
        )
    )
    val ui = _ui.asStateFlow()

    init {
        if (workoutId > 0) load()
        else _ui.value = _ui.value.copy(loading = false)
    }

    private fun load() {
        viewModelScope.launch {
            val workout = repository.remote(workoutId) ?: repository.dto(workoutId)
            if (workout == null) {
                _ui.value = _ui.value.copy(
                    loading = false,
                    error = "No se pudo cargar el entrenamiento.",
                )
                return@launch
            }
            _ui.value = WorkoutEditUiState(
                loading = false,
                isNew = false,
                isSystem = workout.isSystem,
                name = workout.name,
                description = workout.description.orEmpty(),
                prepSeconds = workout.prepSeconds,
                blocks = workout.blocks.map { it.toDraft() },
            )
        }
    }

    fun setName(value: String) { _ui.value = _ui.value.copy(name = value, error = null) }
    fun setDescription(value: String) { _ui.value = _ui.value.copy(description = value) }
    fun setPrepSeconds(value: String) {
        _ui.value = _ui.value.copy(prepSeconds = value.toIntOrNull()?.coerceIn(0, 600) ?: 0)
    }

    fun setError(message: String) {
        _ui.value = _ui.value.copy(error = message)
    }

    fun updateBlock(index: Int, update: (WorkoutBlockDraft) -> WorkoutBlockDraft) {
        val state = _ui.value
        if (index !in state.blocks.indices) return
        _ui.value = state.copy(
            blocks = state.blocks.mapIndexed { i, block ->
                if (i == index) update(block) else block
            }
        )
    }

    fun addBlock() {
        _ui.value = _ui.value.copy(blocks = _ui.value.blocks + WorkoutBlockDraft())
    }

    fun duplicateBlock(index: Int) {
        val state = _ui.value
        val block = state.blocks.getOrNull(index) ?: return
        val copy = block.copy(id = null, name = "${block.name} (copia)")
        val blocks = state.blocks.toMutableList()
        blocks.add(index + 1, copy)
        _ui.value = state.copy(blocks = blocks)
    }

    fun removeBlock(index: Int) {
        val state = _ui.value
        if (state.blocks.size <= 1) {
            _ui.value = state.copy(error = "Debe quedar al menos un bloque.")
            return
        }
        _ui.value = state.copy(
            blocks = state.blocks.filterIndexed { i, _ -> i != index }
        )
    }

    fun moveBlock(index: Int, delta: Int) {
        val state = _ui.value
        val target = index + delta
        if (index !in state.blocks.indices || target !in state.blocks.indices) return
        val blocks = state.blocks.toMutableList()
        val item = blocks.removeAt(index)
        blocks.add(target, item)
        _ui.value = state.copy(blocks = blocks)
    }

    fun save(onSaved: () -> Unit) {
        val state = _ui.value
        if (state.isSystem) {
            _ui.value = state.copy(error = "Duplica la plantilla para poder editarla.")
            return
        }
        val name = state.name.trim()
        if (name.isBlank()) {
            _ui.value = state.copy(error = "El nombre es obligatorio.")
            return
        }
        if (state.blocks.isEmpty()) {
            _ui.value = state.copy(error = "Añade al menos un bloque.")
            return
        }
        if (state.blocks.any { it.name.isBlank() }) {
            _ui.value = state.copy(error = "Todos los bloques necesitan nombre.")
            return
        }

        val payload = WorkoutCreateDto(
            name = name,
            description = state.description.trim().takeIf { it.isNotBlank() },
            prepSeconds = state.prepSeconds.coerceIn(0, 600),
            blocks = state.blocks.map { it.toCreate() },
        )
        _ui.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            val result = if (state.isNew) {
                repository.create(
                    payload.name,
                    payload.description,
                    payload.prepSeconds,
                    payload.blocks,
                )
            } else {
                repository.update(
                    workoutId,
                    payload.name,
                    payload.description,
                    payload.prepSeconds,
                    payload.blocks,
                )
            }
            result.onSuccess {
                _ui.value = _ui.value.copy(saving = false, saved = true)
                onSaved()
            }.onFailure {
                _ui.value = _ui.value.copy(
                    saving = false,
                    error = it.message ?: "No se pudo guardar el entrenamiento.",
                )
            }
        }
    }

    fun duplicate(onDone: (Int) -> Unit) {
        val state = _ui.value
        _ui.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            repository.duplicate(workoutId).onSuccess { workout ->
                _ui.value = _ui.value.copy(saving = false, duplicatedId = workout.id)
                onDone(workout.id)
            }.onFailure {
                _ui.value = _ui.value.copy(
                    saving = false,
                    error = it.message ?: "No se pudo duplicar el entrenamiento.",
                )
            }
        }
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }

    private fun WorkoutDto.blocksForDraft() = blocks

    private fun es.chalkin.app.data.remote.WorkoutBlockDto.toDraft() = WorkoutBlockDraft(
        id = id.takeIf { it > 0 },
        name = name,
        exerciseType = exerciseType,
        notes = notes.orEmpty(),
        edgeDepthMm = edgeDepthMm,
        hand = hand,
        grip = grip,
        addedWeightKg = addedWeightKg,
        bodyWeightKg = bodyWeightKg,
        sets = sets,
        reps = reps,
        workSeconds = workSeconds,
        restSeconds = restSeconds,
        setRestSeconds = setRestSeconds,
        restAfterSeconds = restAfterSeconds,
    )

    private fun WorkoutBlockDraft.toCreate() = WorkoutBlockCreateDto(
        id = id,
        name = name.trim(),
        exerciseType = exerciseType,
        notes = notes.trim().takeIf { it.isNotBlank() },
        edgeDepthMm = edgeDepthMm,
        hand = hand?.takeIf { it.isNotBlank() },
        grip = grip?.takeIf { it.isNotBlank() },
        addedWeightKg = addedWeightKg,
        bodyWeightKg = bodyWeightKg,
        sets = sets.coerceAtLeast(1),
        reps = reps.coerceAtLeast(1),
        workSeconds = workSeconds.coerceAtLeast(1),
        restSeconds = restSeconds.coerceAtLeast(0),
        setRestSeconds = setRestSeconds.coerceAtLeast(0),
        restAfterSeconds = restAfterSeconds.coerceAtLeast(0),
    )
}
