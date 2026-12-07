package es.chalkin.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.BuildConfig
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.apiMessage
import es.chalkin.app.data.remote.AdminUserDto
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.CompetitionCreateDto
import es.chalkin.app.data.remote.CompetitionDto
import es.chalkin.app.data.remote.CompetitionPointDto
import es.chalkin.app.data.remote.GradeDto
import es.chalkin.app.data.remote.GymDto
import es.chalkin.app.data.remote.GymVerificationDto
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AdminUiState(
    val loading: Boolean = true,
    val authorized: Boolean = false,
    val error: String? = null,
    val userQuery: String = "",
    val users: List<AdminUserDto> = emptyList(),
    val resetLink: String? = null,
    val resetEmail: String? = null,
    val resetSubject: String? = null,
    val resetBody: String? = null,
    val invitationLink: String? = null,
    val gyms: List<GymDto> = emptyList(),
    val updatingGymId: Int? = null,
    val competitions: List<CompetitionDto> = emptyList(),
    // competition form
    val formVisible: Boolean = false,
    val editingId: Int? = null,
    val formName: String = "",
    val formDescription: String = "",
    val formGymId: Int? = null,
    val formStart: String = "",
    val formEnd: String = "",
    val formStatus: String = "active",
    val formGrades: List<GradeDto> = emptyList(),
    val formPoints: Map<Int, String> = emptyMap(),
    val formRestWeeks: Set<Int> = emptySet(),
    val formTotalWeeks: Int = 0,
    val saving: Boolean = false,
)

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val api: ChalkinApi,
    private val catalog: CatalogRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(AdminUiState())
    val ui = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val authorized = runCatching { api.adminMe() }.isSuccess
            _ui.value = _ui.value.copy(loading = false, authorized = authorized)
            if (authorized) {
                loadUsers("")
                loadGyms()
                loadCompetitions()
            }
        }
    }

    fun loadUsers(query: String) {
        _ui.value = _ui.value.copy(userQuery = query)
        viewModelScope.launch {
            runCatching { api.adminUsers(query) }
                .onSuccess { _ui.value = _ui.value.copy(users = it, error = null) }
                .onFailure { _ui.value = _ui.value.copy(error = it.apiMessage("No se pudieron buscar usuarios.")) }
        }
    }

    fun generateReset(user: AdminUserDto) {
        viewModelScope.launch {
            runCatching { api.generatePasswordReset(user.id) }
                .onSuccess {
                    val base = BuildConfig.API_BASE_URL.trimEnd('/')
                    val url = base + it.resetPath
                    _ui.value = _ui.value.copy(
                        resetLink = url,
                        resetEmail = user.email,
                        resetSubject = it.emailSubject,
                        resetBody = it.emailBody.replace("{link}", url),
                        error = null,
                    )
                }
                .onFailure { _ui.value = _ui.value.copy(error = it.apiMessage("No se pudo generar el enlace.")) }
        }
    }

    fun generateInvitation() {
        viewModelScope.launch {
            runCatching { api.generateInvitation() }
                .onSuccess {
                    val base = BuildConfig.API_BASE_URL.trimEnd('/')
                    _ui.value = _ui.value.copy(invitationLink = base + it.link, error = null)
                }
                .onFailure { _ui.value = _ui.value.copy(error = it.apiMessage("No se pudo generar la invitación.")) }
        }
    }

    private fun loadGyms() {
        viewModelScope.launch {
            runCatching { api.gyms() }
                .onSuccess { _ui.value = _ui.value.copy(gyms = it) }
        }
    }

    fun toggleGym(gym: GymDto) {
        _ui.value = _ui.value.copy(updatingGymId = gym.id)
        viewModelScope.launch {
            runCatching { api.setGymVerification(gym.id, GymVerificationDto(!gym.isVerified)) }
                .onSuccess { updated ->
                    _ui.value = _ui.value.copy(
                        gyms = _ui.value.gyms.map { if (it.id == updated.id) updated else it },
                        updatingGymId = null,
                    )
                    catalog.refresh()
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        updatingGymId = null,
                        error = it.apiMessage("No se pudo cambiar la verificación."),
                    )
                }
        }
    }

    private fun loadCompetitions() {
        viewModelScope.launch {
            runCatching { api.competitions() }
                .onSuccess { _ui.value = _ui.value.copy(competitions = it) }
        }
    }

    fun openNewCompetition() {
        val gymId = _ui.value.gyms.firstOrNull()?.id
        _ui.value = _ui.value.copy(
            formVisible = true,
            editingId = null,
            formName = "",
            formDescription = "",
            formGymId = gymId,
            formStart = LocalDate.now().toString(),
            formEnd = LocalDate.now().plusWeeks(7).toString(),
            formStatus = "active",
            formPoints = emptyMap(),
            formRestWeeks = emptySet(),
            formTotalWeeks = 8,
            formGrades = emptyList(),
        )
        gymId?.let { loadGrades(it) }
    }

    fun editCompetition(competition: CompetitionDto) {
        _ui.value = _ui.value.copy(
            formVisible = true,
            editingId = competition.id,
            formName = competition.name,
            formDescription = competition.description.orEmpty(),
            formGymId = competition.gymId,
            formStart = competition.startDate,
            formEnd = competition.endDate,
            formStatus = competition.status,
            formPoints = competition.points.associate {
                it.gradeId to it.points.toString()
            },
            formRestWeeks = competition.weekOffsets.toSet(),
            formTotalWeeks = competition.totalWeeks,
        )
        loadGrades(competition.gymId, competition.points)
    }

    fun closeCompetitionForm() {
        _ui.value = _ui.value.copy(formVisible = false)
    }

    fun setFormName(value: String) { _ui.value = _ui.value.copy(formName = value) }
    fun setFormDescription(value: String) { _ui.value = _ui.value.copy(formDescription = value) }
    fun setFormStart(value: String) {
        _ui.value = _ui.value.copy(
            formStart = value,
            formTotalWeeks = computeWeeks(value, _ui.value.formEnd),
        )
    }

    fun setFormEnd(value: String) {
        _ui.value = _ui.value.copy(
            formEnd = value,
            formTotalWeeks = computeWeeks(_ui.value.formStart, value),
        )
    }
    fun setFormStatus(value: String) { _ui.value = _ui.value.copy(formStatus = value) }

    fun setFormGym(gymId: Int) {
        _ui.value = _ui.value.copy(formGymId = gymId, formPoints = emptyMap())
        loadGrades(gymId)
    }

    fun setPoints(gradeId: Int, value: String) {
        _ui.value = _ui.value.copy(
            formPoints = _ui.value.formPoints + (gradeId to value.filter(Char::isDigit)),
        )
    }

    fun toggleRestWeek(week: Int) {
        val current = _ui.value.formRestWeeks
        _ui.value = _ui.value.copy(
            formRestWeeks = if (week in current) current - week else current + week,
        )
    }

    fun saveCompetition() {
        val state = _ui.value
        if (state.formName.isBlank()) {
            _ui.value = state.copy(error = "El nombre de la liga es obligatorio.")
            return
        }
        val gymId = state.formGymId
        if (gymId == null) {
            _ui.value = state.copy(error = "Elige un gimnasio.")
            return
        }
        val start = runCatching { LocalDate.parse(state.formStart) }.getOrNull()
        val end = runCatching { LocalDate.parse(state.formEnd) }.getOrNull()
        if (start == null || end == null || end.isBefore(start)) {
            _ui.value = state.copy(error = "Revisa las fechas de inicio y fin.")
            return
        }
        val totalWeeks = (ChronoUnit.DAYS.between(start, end) / 7 + 1)
            .toInt()
            .coerceIn(1, 52)
        val body = CompetitionCreateDto(
            name = state.formName.trim(),
            description = state.formDescription.trim().takeIf { it.isNotBlank() },
            gymId = gymId,
            startDate = state.formStart,
            endDate = state.formEnd,
            status = state.formStatus,
            weekOffsets = state.formRestWeeks.filter { it in 1..totalWeeks }.sorted(),
            points = state.formGrades.mapNotNull { grade ->
                val points = state.formPoints[grade.id]?.toIntOrNull() ?: 0
                if (points > 0 || state.formPoints.containsKey(grade.id)) {
                    CompetitionPointDto(grade.id, points)
                } else {
                    null
                }
            },
        )
        _ui.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching {
                val id = state.editingId
                if (id == null) {
                    api.createCompetition(body)
                } else {
                    api.updateCompetition(id, body)
                    api.setCompetitionPoints(id, body.points)
                }
            }.onSuccess {
                _ui.value = _ui.value.copy(saving = false, formVisible = false)
                loadCompetitions()
            }.onFailure {
                _ui.value = _ui.value.copy(
                    saving = false,
                    error = it.apiMessage("No se pudo guardar la liga."),
                )
            }
        }
    }

    fun deleteCompetition(competition: CompetitionDto) {
        viewModelScope.launch {
            runCatching { api.deleteCompetition(competition.id) }
                .onSuccess { loadCompetitions() }
                .onFailure {
                    _ui.value = _ui.value.copy(error = it.apiMessage("No se pudo borrar la liga."))
                }
        }
    }

    private fun loadGrades(gymId: Int, existingPoints: List<es.chalkin.app.data.remote.CompetitionPointResponseDto> = emptyList()) {
        viewModelScope.launch {
            runCatching { api.gym(gymId).grades }
                .onSuccess { grades ->
                    val points = _ui.value.formPoints.toMutableMap()
                    existingPoints.forEach { points[it.gradeId] = it.points.toString() }
                    _ui.value = _ui.value.copy(
                        formGrades = grades,
                        formPoints = points,
                        formTotalWeeks = computeWeeks(_ui.value.formStart, _ui.value.formEnd),
                    )
                }
        }
    }

    private fun computeWeeks(start: String, end: String): Int {
        val s = runCatching { LocalDate.parse(start) }.getOrNull() ?: return 0
        val e = runCatching { LocalDate.parse(end) }.getOrNull() ?: return 0
        if (e.isBefore(s)) return 0
        return (ChronoUnit.DAYS.between(s, e) / 7 + 1).toInt().coerceIn(1, 52)
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }
}
