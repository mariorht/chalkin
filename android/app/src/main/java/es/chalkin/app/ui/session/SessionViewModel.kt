package es.chalkin.app.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.SessionPatchDto
import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.sync.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionUiState(
    val session: SessionWithAscents? = null,
    val grades: List<GradeEntity> = emptyList(),
    val gymName: String = "",
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val syncScheduler: SyncScheduler,
    private val api: ChalkinApi,
) : ViewModel() {
    private val localId: Long = savedStateHandle.get<Long>("localId") ?: 0L

    private val sessionFlow: StateFlow<SessionWithAscents?> =
        sessions.observeSession(localId).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    private val gradesFlow = sessionFlow.flatMapLatest { item ->
        val gymId = item?.session?.gymId
        if (gymId == null) flowOf(emptyList()) else catalog.grades(gymId)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _gymName = MutableStateFlow("")
    val gymName = _gymName.asStateFlow()

    val ui: StateFlow<SessionUiState> = kotlinx.coroutines.flow.combine(
        sessionFlow,
        gradesFlow,
        _gymName,
    ) { session, grades, gymName ->
        SessionUiState(session = session, grades = grades, gymName = gymName)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SessionUiState(),
    )

    init {
        viewModelScope.launch {
            sessionFlow.collect { item ->
                val gymId = item?.session?.gymId
                _gymName.value = if (gymId == null) {
                    "Entrenamiento en casa"
                } else {
                    catalog.gym(gymId)?.name ?: "Gimnasio"
                }
            }
        }
    }

    fun addAscent(
        gradeId: Int,
        status: String,
        attempts: Int,
        notes: String?,
    ) {
        viewModelScope.launch {
            sessions.addAscent(
                sessionLocalId = localId,
                gradeId = gradeId,
                status = status,
                attempts = attempts,
                notes = notes?.takeIf { it.isNotBlank() },
            )
        }
    }

    fun addExercise(
        type: String,
        sets: Int?,
        reps: String?,
        weight: Double?,
        notes: String?,
    ) {
        viewModelScope.launch {
            sessions.addExercise(
                sessionLocalId = localId,
                exerciseType = type,
                sets = sets,
                reps = reps,
                weight = weight,
                notes = notes,
            )
        }
    }

    fun deleteExercise(localId: Long, serverId: Int?) {
        viewModelScope.launch {
            if (serverId != null) {
                runCatching { api.deleteExercise(serverId) }
            }
            sessions.deleteExercise(localId)
        }
    }

    fun finish() {
        viewModelScope.launch { sessions.finishSession(localId) }
    }

    fun syncNow() {
        syncScheduler.enqueueNow()
    }

    fun rename(title: String, subtitle: String, onDone: () -> Unit) {
        val item = ui.value.session ?: return
        val cleanSubtitle = subtitle.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            sessions.renameSession(localId, title, cleanSubtitle)
            item.session.serverId?.let { serverId ->
                runCatching {
                    api.updateSession(
                        serverId,
                        SessionPatchDto(title = title, subtitle = cleanSubtitle),
                    )
                }
            }
            onDone()
        }
    }

    fun uploadToStrava(serverId: Int, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                val response = api.uploadSessionToStrava(serverId)
                response.stravaUrl
                    ?: response.stravaActivityId?.let { "https://www.strava.com/activities/$it" }
                    ?: error("Strava no devolvió la actividad.")
            }
            onResult(result)
        }
    }

    fun delete(onDone: () -> Unit) {
        val item = ui.value.session ?: return
        viewModelScope.launch {
            val serverId = item.session.serverId
            if (serverId != null) {
                val result = runCatching { api.deleteSession(serverId) }
                if (result.isFailure) return@launch
            }
            sessions.delete(localId)
            onDone()
        }
    }

    fun defaultStatus(): String = AscentStatus.SEND
}
