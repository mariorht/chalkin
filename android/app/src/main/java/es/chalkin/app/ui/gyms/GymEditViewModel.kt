package es.chalkin.app.ui.gyms

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.apiMessage
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.GradeCreateDto
import es.chalkin.app.data.remote.GradeDto
import es.chalkin.app.data.remote.GradeUpdateDto
import es.chalkin.app.data.remote.GymCreateDto
import es.chalkin.app.data.remote.GymUpdateDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GymEditUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val isNew: Boolean = true,
    val name: String = "",
    val location: String = "",
    val gradingSystem: String = "colors",
    val grades: List<GradeDto> = emptyList(),
    val error: String? = null,
    val saved: Boolean = false,
)

@HiltViewModel
class GymEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val api: ChalkinApi,
    private val catalog: CatalogRepository,
) : ViewModel() {
    private val gymId: Int = savedStateHandle.get<Int>("gymId") ?: -1
    private val _ui = MutableStateFlow(GymEditUiState(isNew = gymId <= 0))
    val ui = _ui.asStateFlow()

    init {
        if (gymId <= 0) {
            _ui.value = _ui.value.copy(loading = false)
        } else {
            load()
        }
    }

    fun load() {
        viewModelScope.launch {
            runCatching { api.gym(gymId) }
                .onSuccess { gym ->
                    _ui.value = _ui.value.copy(
                        loading = false,
                        isNew = false,
                        name = gym.name,
                        location = gym.location.orEmpty(),
                        gradingSystem = gym.gradingSystemType ?: "colors",
                        grades = gym.grades.sortedBy { it.order },
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loading = false,
                        error = it.apiMessage("No se pudo cargar el gimnasio."),
                    )
                }
        }
    }

    fun setName(value: String) { _ui.value = _ui.value.copy(name = value, error = null) }
    fun setLocation(value: String) { _ui.value = _ui.value.copy(location = value, error = null) }
    fun setGradingSystem(value: String) { _ui.value = _ui.value.copy(gradingSystem = value) }

    fun save(onSaved: () -> Unit) {
        val state = _ui.value
        if (state.name.isBlank()) {
            _ui.value = state.copy(error = "El nombre del gimnasio es obligatorio.")
            return
        }
        _ui.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            val result = runCatching {
                if (state.isNew) {
                    api.createGym(
                        GymCreateDto(
                            name = state.name.trim(),
                            location = state.location.trim().takeIf { it.isNotBlank() },
                            gradingSystemType = state.gradingSystem,
                        )
                    )
                } else {
                    api.updateGym(
                        gymId,
                        GymUpdateDto(
                            name = state.name.trim(),
                            location = state.location.trim().takeIf { it.isNotBlank() },
                            gradingSystemType = state.gradingSystem,
                        ),
                    )
                }
            }
            result.onSuccess {
                catalog.refresh()
                _ui.value = _ui.value.copy(saving = false, saved = true)
                onSaved()
            }.onFailure {
                _ui.value = _ui.value.copy(
                    saving = false,
                    error = it.apiMessage("No se pudo guardar el gimnasio."),
                )
            }
        }
    }

    fun addGrade(label: String, color: String, difficulty: String) {
        val state = _ui.value
        if (state.isNew || gymId <= 0) {
            _ui.value = state.copy(error = "Guarda el gimnasio antes de añadir grados.")
            return
        }
        val value = difficulty.replace(',', '.').toDoubleOrNull()
        if (label.isBlank() || value == null) {
            _ui.value = state.copy(error = "Indica nombre y dificultad del grado.")
            return
        }
        _ui.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching {
                api.createGrade(
                    GradeCreateDto(
                        gymId = gymId,
                        label = label.trim(),
                        colorHex = normalizeColor(color),
                        relativeDifficulty = value,
                        order = state.grades.size,
                    )
                )
            }.onSuccess { grade ->
                _ui.value = _ui.value.copy(
                    saving = false,
                    grades = (_ui.value.grades + grade).sortedBy { it.order },
                )
                catalog.refresh()
            }.onFailure {
                _ui.value = _ui.value.copy(
                    saving = false,
                    error = it.apiMessage("No se pudo crear el grado."),
                )
            }
        }
    }

    fun updateGrade(grade: GradeDto, label: String, color: String, difficulty: String) {
        val value = difficulty.replace(',', '.').toDoubleOrNull()
        if (label.isBlank() || value == null) {
            _ui.value = _ui.value.copy(error = "Indica nombre y dificultad del grado.")
            return
        }
        _ui.value = _ui.value.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching {
                api.updateGrade(
                    grade.id,
                    GradeUpdateDto(
                        label = label.trim(),
                        colorHex = normalizeColor(color),
                        relativeDifficulty = value,
                        order = grade.order,
                    ),
                )
            }.onSuccess { updated ->
                _ui.value = _ui.value.copy(
                    saving = false,
                    grades = _ui.value.grades.map { if (it.id == updated.id) updated else it },
                )
                catalog.refresh()
            }.onFailure {
                _ui.value = _ui.value.copy(
                    saving = false,
                    error = it.apiMessage("No se pudo guardar el grado."),
                )
            }
        }
    }

    fun deleteGrade(grade: GradeDto) {
        _ui.value = _ui.value.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching { api.deleteGrade(grade.id) }
                .onSuccess {
                    _ui.value = _ui.value.copy(saving = false)
                    load()
                    catalog.refresh()
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        saving = false,
                        error = it.apiMessage("No se pudo borrar el grado."),
                    )
                }
        }
    }

    fun restoreGrade(grade: GradeDto) {
        _ui.value = _ui.value.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching { api.restoreGrade(grade.id) }
                .onSuccess {
                    _ui.value = _ui.value.copy(saving = false)
                    load()
                    catalog.refresh()
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        saving = false,
                        error = it.apiMessage("No se pudo restaurar el grado."),
                    )
                }
        }
    }

    fun deleteGym(onDeleted: () -> Unit) {
        if (gymId <= 0) return
        _ui.value = _ui.value.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching { api.deleteGym(gymId) }
                .onSuccess {
                    catalog.refresh()
                    onDeleted()
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        saving = false,
                        error = it.apiMessage("No se pudo borrar el gimnasio."),
                    )
                }
        }
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }

    private fun normalizeColor(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return null
        return if (trimmed.startsWith("#")) trimmed.uppercase() else "#$trimmed".uppercase()
    }
}
