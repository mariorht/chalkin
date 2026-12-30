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
import es.chalkin.app.data.remote.GymBoardCreateDto
import es.chalkin.app.data.remote.GymBoardDto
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
    val latitude: String = "",
    val longitude: String = "",
    val gradingSystem: String = "colors",
    val preset: String = "extended",
    val hasRope: Boolean = false,
    val boards: List<GymBoardDto> = emptyList(),
    val selectedBoards: Set<String> = emptySet(),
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
                    val boards = gym.boards.filter { it.isActive }
                    _ui.value = _ui.value.copy(
                        loading = false,
                        isNew = false,
                        name = gym.name,
                        location = gym.location.orEmpty(),
                        latitude = gym.latitude?.toString().orEmpty(),
                        longitude = gym.longitude?.toString().orEmpty(),
                        gradingSystem = gym.gradingSystemType ?: "colors",
                        hasRope = gym.hasRope,
                        boards = boards,
                        selectedBoards = boards.map { it.boardType }.toSet(),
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
    fun setLatitude(value: String) { _ui.value = _ui.value.copy(latitude = value) }
    fun setLongitude(value: String) { _ui.value = _ui.value.copy(longitude = value) }
    fun setCoordinates(latitude: Double, longitude: Double) {
        _ui.value = _ui.value.copy(
            latitude = latitude.toString(),
            longitude = longitude.toString(),
        )
    }
    fun setGradingSystem(value: String) {
        _ui.value = _ui.value.copy(gradingSystem = value)
    }

    fun setHasRope(value: Boolean) {
        _ui.value = _ui.value.copy(hasRope = value)
    }

    fun toggleBoard(boardType: String) {
        val selected = _ui.value.selectedBoards.toMutableSet()
        if (!selected.add(boardType)) selected.remove(boardType)
        _ui.value = _ui.value.copy(selectedBoards = selected)
    }

    fun setPreset(value: String) {
        _ui.value = _ui.value.copy(preset = value)
    }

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
                            latitude = state.latitude.replace(',', '.').toDoubleOrNull(),
                            longitude = state.longitude.replace(',', '.').toDoubleOrNull(),
                            gradingSystemType = state.gradingSystem,
                            hasRope = state.hasRope,
                        )
                    )
                } else {
                    api.updateGym(
                        gymId,
                        GymUpdateDto(
                            name = state.name.trim(),
                            location = state.location.trim().takeIf { it.isNotBlank() },
                            latitude = state.latitude.replace(',', '.').toDoubleOrNull(),
                            longitude = state.longitude.replace(',', '.').toDoubleOrNull(),
                            gradingSystemType = state.gradingSystem,
                            hasRope = state.hasRope,
                        ),
                    )
                }
            }
            result.onSuccess { gym ->
                // Boards are information only; the backend seeds each board's
                // default scale. Sync the selection before creating grades.
                val boardsResult = runCatching {
                    state.selectedBoards.forEach { boardType ->
                        val exists = state.boards.any {
                            it.isActive && it.boardType == boardType
                        }
                        if (!exists) {
                            api.createGymBoard(gym.id, GymBoardCreateDto(boardType))
                        }
                    }
                    state.boards.filter { it.isActive }.forEach { board ->
                        if (board.boardType !in state.selectedBoards) {
                            api.deleteGymBoard(gym.id, board.id)
                        }
                    }
                }
                if (boardsResult.isFailure) {
                    _ui.value = _ui.value.copy(
                        saving = false,
                        error = boardsResult.exceptionOrNull()?.apiMessage(
                            "No se pudieron guardar las placas."
                        ) ?: "No se pudieron guardar las placas.",
                    )
                    return@onSuccess
                }

                if (state.isNew) {
                    val gradesResult = runCatching {
                        defaultGrades(state.gradingSystem, state.preset).forEachIndexed { index, grade ->
                            api.createGrade(
                                GradeCreateDto(
                                    gymId = gym.id,
                                    label = grade.first,
                                    colorHex = grade.second,
                                    relativeDifficulty = grade.third,
                                    order = index,
                                )
                            )
                        }
                    }
                    if (gradesResult.isFailure) {
                        _ui.value = _ui.value.copy(
                            saving = false,
                            error = gradesResult.exceptionOrNull()?.apiMessage(
                                "El gimnasio se creó, pero no sus grados."
                            ) ?: "El gimnasio se creó, pero no sus grados.",
                        )
                        return@onSuccess
                    }
                }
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

    fun addGrade(
        label: String,
        color: String,
        difficulty: String,
        discipline: String = "boulder",
        boardType: String? = null,
    ) {
        val state = _ui.value
        if (state.isNew || gymId <= 0) {
            _ui.value = state.copy(error = "Guarda el gimnasio antes de añadir grados.")
            return
        }
        val value = difficulty.replace(',', '.').toDoubleOrNull()
        val normalizedColor = normalizeColor(color)
        if (label.isBlank() || value == null) {
            _ui.value = state.copy(error = "Indica nombre y dificultad del grado.")
            return
        }
        if (normalizedColor == null) {
            _ui.value = state.copy(error = "El color debe tener formato #RRGGBB.")
            return
        }
        if (discipline == "board" && boardType.isNullOrBlank()) {
            _ui.value = state.copy(error = "Elige la placa del grado.")
            return
        }
        _ui.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching {
                api.createGrade(
                    GradeCreateDto(
                        gymId = gymId,
                        label = label.trim(),
                        colorHex = normalizedColor,
                        relativeDifficulty = value,
                        order = state.grades.size,
                        discipline = discipline,
                        boardType = boardType.takeIf { discipline == "board" },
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

    fun updateGrade(
        grade: GradeDto,
        label: String,
        color: String,
        difficulty: String,
        discipline: String = grade.discipline,
        boardType: String? = grade.boardType,
    ) {
        val value = difficulty.replace(',', '.').toDoubleOrNull()
        val normalizedColor = normalizeColor(color)
        if (label.isBlank() || value == null) {
            _ui.value = _ui.value.copy(error = "Indica nombre y dificultad del grado.")
            return
        }
        if (normalizedColor == null) {
            _ui.value = _ui.value.copy(error = "El color debe tener formato #RRGGBB.")
            return
        }
        if (discipline == "board" && boardType.isNullOrBlank()) {
            _ui.value = _ui.value.copy(error = "Elige la placa del grado.")
            return
        }
        _ui.value = _ui.value.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching {
                api.updateGrade(
                    grade.id,
                    GradeUpdateDto(
                        label = label.trim(),
                        colorHex = normalizedColor,
                        relativeDifficulty = value,
                        order = grade.order,
                        discipline = discipline,
                        boardType = boardType.takeIf { discipline == "board" },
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

    fun setError(message: String) {
        _ui.value = _ui.value.copy(error = message)
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }

    private fun defaultGrades(
        system: String,
        preset: String,
    ): List<Triple<String, String, Double>> =
        when (system) {
            "v-scale" -> listOf(
                Triple("V0-V1", "#22C55E", 1.0),
                Triple("V2-V3", "#3B82F6", 3.0),
                Triple("V4-V5", "#EAB308", 5.0),
                Triple("V6-V7", "#F97316", 7.0),
                Triple("V8-V9", "#EF4444", 9.0),
                Triple("V10+", "#1F2937", 11.0),
            )
            "font-scale" -> listOf(
                Triple("4", "#22C55E", 1.0),
                Triple("5", "#3B82F6", 3.0),
                Triple("6A", "#EAB308", 5.0),
                Triple("6B", "#F97316", 6.0),
                Triple("7A", "#EF4444", 7.0),
                Triple("7B", "#EC4899", 8.0),
                Triple("8A", "#1F2937", 9.0),
                Triple("8B", "#6B7280", 10.0),
                Triple("9A", "#111827", 11.0),
            )
            "circuit" -> (1..12).map { index ->
                Triple(
                    index.toString(),
                    when {
                        index <= 3 -> "#22C55E"
                        index <= 6 -> "#3B82F6"
                        index <= 9 -> "#EAB308"
                        else -> "#EF4444"
                    },
                    index.toDouble(),
                )
            }
            "colors" -> if (preset == "basic") {
                listOf(
                    Triple("Verde", "#22C55E", 2.0),
                    Triple("Azul", "#3B82F6", 4.0),
                    Triple("Amarillo", "#EAB308", 5.0),
                    Triple("Rojo", "#EF4444", 7.0),
                    Triple("Negro", "#1F2937", 9.0),
                )
            } else {
                listOf(
                    Triple("Blanco", "#FFFFFF", 1.0),
                    Triple("Verde", "#22C55E", 2.0),
                    Triple("Azul", "#3B82F6", 3.0),
                    Triple("Amarillo", "#EAB308", 5.0),
                    Triple("Naranja", "#F97316", 6.0),
                    Triple("Rojo", "#EF4444", 7.0),
                    Triple("Negro", "#1F2937", 9.0),
                    Triple("Rosa", "#EC4899", 11.0),
                )
            }
            else -> listOf(
                Triple("Verde", "#22C55E", 2.0),
                Triple("Azul", "#3B82F6", 4.0),
                Triple("Amarillo", "#EAB308", 5.0),
                Triple("Rojo", "#EF4444", 7.0),
                Triple("Negro", "#1F2937", 9.0),
            )
        }

    private fun normalizeColor(value: String): String? {
        val trimmed = value.trim().uppercase()
        if (trimmed.isBlank()) return null
        val hex = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
        return if (Regex("^#[0-9A-F]{6}$").matches(hex)) hex else null
    }
}
