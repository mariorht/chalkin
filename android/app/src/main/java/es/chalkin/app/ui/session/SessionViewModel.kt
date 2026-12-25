package es.chalkin.app.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.SenseRepInput
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.SessionPatchDto
import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.sense.SenseConnectionManager
import es.chalkin.app.sense.ble.SenseConnectionState
import es.chalkin.app.sense.domain.ForceMetrics
import es.chalkin.app.sync.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionUiState(
    val session: SessionWithAscents? = null,
    val grades: List<GradeEntity> = emptyList(),
    val boards: List<es.chalkin.app.data.local.GymBoardEntity> = emptyList(),
    val gymName: String = "",
    val gymHasRope: Boolean = false,
)

data class SenseCaptureState(
    val connected: Boolean = false,
    val recording: Boolean = false,
    val currentKg: Double = 0.0,
    val setIndex: Int = 1,
    val reps: List<SenseRepInput> = emptyList(),
    val error: String? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val syncScheduler: SyncScheduler,
    private val api: ChalkinApi,
    private val sense: SenseConnectionManager,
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
        if (gymId == null) flowOf(emptyList()) else catalog.allGrades(gymId)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val boardsFlow = sessionFlow.flatMapLatest { item ->
        val gymId = item?.session?.gymId
        if (gymId == null) flowOf(emptyList()) else catalog.boards(gymId)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _gymName = MutableStateFlow("")
    val gymName = _gymName.asStateFlow()

    private val _gymHasRope = MutableStateFlow(false)

    private val _league = MutableStateFlow<es.chalkin.app.data.remote.CompetitionDto?>(null)
    val league = _league.asStateFlow()

    private val _sense = MutableStateFlow(SenseCaptureState())
    val senseState = _sense.asStateFlow()
    private val metrics = ForceMetrics()

    val ui: StateFlow<SessionUiState> = kotlinx.coroutines.flow.combine(
        sessionFlow,
        gradesFlow,
        boardsFlow,
        _gymName,
        _gymHasRope,
    ) { session, grades, boards, gymName, gymHasRope ->
        SessionUiState(
            session = session,
            grades = grades,
            boards = boards,
            gymName = gymName,
            gymHasRope = gymHasRope,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SessionUiState(),
    )

    init {
        viewModelScope.launch {
            sessionFlow
                .map { item -> item?.session?.gymId to (item?.session?.endedAt == null) }
                .distinctUntilChanged()
                .collect { (gymId, isActive) ->
                    val gym = gymId?.let { catalog.gym(it) }
                    _gymName.value = if (gymId == null) {
                        "Entrenamiento en casa"
                    } else {
                        gym?.name ?: "Gimnasio"
                    }
                    _gymHasRope.value = gym?.hasRope == true
                    if (gymId != null && isActive) {
                        _league.value = runCatching { api.runningCompetition(gymId) }.getOrNull()
                    } else {
                        _league.value = null
                    }
                }
        }
        viewModelScope.launch {
            sense.state.collect { state ->
                _sense.update { it.copy(connected = state is SenseConnectionState.Connected) }
            }
        }
        viewModelScope.launch {
            sense.frames.collect { frame ->
                if (!_sense.value.recording) return@collect
                var current = _sense.value.currentKg
                frame.samples.forEach { sample ->
                    current = sample.kg
                    val snapshot = metrics.addSample(sample.tsMs, sample.kg)
                    snapshot.pullEnded?.let { pull ->
                        val state = _sense.value
                        val rep = SenseRepInput(
                            setIndex = state.setIndex,
                            repIndex = state.reps.count { it.setIndex == state.setIndex } + 1,
                            peakForceKg = pull.peakKg,
                            meanForceKg = pull.meanKg,
                            rfdKgS = pull.rfdKgS,
                            tutS = pull.tutS,
                            durationS = pull.durationS,
                        )
                        _sense.update { it.copy(reps = it.reps + rep) }
                    }
                }
                _sense.update { it.copy(currentKg = current) }
            }
        }
        viewModelScope.launch {
            sense.errors.collect { error ->
                if (_sense.value.recording) {
                    _sense.update { it.copy(error = error) }
                }
            }
        }
    }

    fun startSenseCapture() {
        metrics.reset()
        _sense.update {
            it.copy(recording = true, currentKg = 0.0, error = null)
        }
    }

    fun stopSenseCapture() {
        _sense.update { it.copy(recording = false, currentKg = 0.0) }
    }

    fun newSenseSet() {
        stopSenseCapture()
        _sense.update {
            it.copy(setIndex = it.setIndex + 1, currentKg = 0.0, error = null)
        }
    }

    fun clearSenseCapture() {
        metrics.reset()
        _sense.update {
            SenseCaptureState(connected = it.connected)
        }
    }

    fun addAscent(
        gradeId: Int,
        status: String,
        attempts: Int,
        notes: String?,
        boardType: String? = null,
        climbName: String? = null,
        angle: Int? = null,
        competitionId: Int? = null,
        competitionBlock: Int? = null,
    ) {
        viewModelScope.launch {
            sessions.addAscent(
                sessionLocalId = localId,
                gradeId = gradeId,
                status = status,
                attempts = attempts,
                notes = notes?.takeIf { it.isNotBlank() },
                boardType = boardType,
                climbName = climbName,
                angle = angle,
                competitionId = competitionId,
                competitionBlock = competitionBlock,
            )
        }
    }

    fun addExercise(
        type: String,
        sets: Int?,
        reps: String?,
        weight: Double?,
        notes: String?,
        protocol: String? = null,
        edgeDepthMm: Int? = null,
        hand: String? = null,
        grip: String? = null,
        addedWeightKg: Double? = null,
        bodyWeightKg: Double? = null,
    ) {
        val captured = _sense.value.reps
        viewModelScope.launch {
            val exerciseId = sessions.addExercise(
                sessionLocalId = localId,
                exerciseType = type,
                sets = sets,
                reps = reps,
                weight = weight,
                notes = notes,
                protocol = protocol,
                edgeDepthMm = edgeDepthMm,
                hand = hand,
                grip = grip,
                addedWeightKg = addedWeightKg,
                bodyWeightKg = bodyWeightKg,
            )
            sessions.addSenseReps(localId, exerciseId, captured)
            clearSenseCapture()
        }
    }

    fun updateExercise(
        exercise: es.chalkin.app.data.local.LocalExerciseEntity,
        type: String,
        sets: Int?,
        reps: String?,
        weight: Double?,
        notes: String?,
        protocol: String? = null,
        edgeDepthMm: Int? = null,
        hand: String? = null,
        grip: String? = null,
        addedWeightKg: Double? = null,
        bodyWeightKg: Double? = null,
    ) {
        val captured = _sense.value.reps
        viewModelScope.launch {
            val patchedRemotely = exercise.serverId?.let { id ->
                runCatching {
                    api.updateExercise(
                        id,
                        es.chalkin.app.data.remote.ExercisePatchDto(
                            exerciseType = type,
                            sets = sets,
                            reps = reps,
                            weight = weight,
                            notes = notes?.takeIf { it.isNotBlank() },
                            protocol = protocol?.takeIf { it.isNotBlank() },
                            edgeDepthMm = edgeDepthMm,
                            hand = hand,
                            grip = grip,
                            addedWeightKg = addedWeightKg,
                            bodyWeightKg = bodyWeightKg,
                        ),
                    )
                }.isSuccess
            } ?: false

            sessions.updateExercise(
                exercise, type, sets, reps, weight, notes,
                protocol, edgeDepthMm, hand, grip, addedWeightKg, bodyWeightKg,
                markPending = !patchedRemotely,
            )
            sessions.addSenseReps(localId, exercise.localId, captured)
            clearSenseCapture()
        }
    }

    fun deleteExercise(localId: Long, serverId: Int?) {
        viewModelScope.launch {
            if (serverId != null) {
                val deleted = runCatching { api.deleteExercise(serverId) }.isSuccess
                if (!deleted) return@launch
            }
            sessions.deleteExercise(localId)
        }
    }

    fun deleteAscent(ascent: es.chalkin.app.data.local.LocalAscentEntity) {
        viewModelScope.launch {
            val serverId = ascent.serverId
            if (serverId != null) {
                val deleted = runCatching { api.deleteAscent(serverId) }.isSuccess
                if (!deleted) return@launch
            }
            sessions.deleteAscent(ascent.localId)
        }
    }

    fun updateAscent(
        ascent: es.chalkin.app.data.local.LocalAscentEntity,
        status: String,
        attempts: Int,
        notes: String?,
    ) {
        viewModelScope.launch {
            val patchedRemotely = ascent.serverId?.let { id ->
                runCatching {
                    api.updateAscent(
                        id,
                        es.chalkin.app.data.remote.AscentPatchDto(
                            status = status,
                            attempts = attempts,
                            notes = notes?.takeIf { it.isNotBlank() },
                        ),
                    )
                }.isSuccess
            } ?: false
            sessions.updateAscent(
                ascent, status, attempts, notes,
                markPending = !patchedRemotely,
            )
        }
    }

    fun reopen(onDone: () -> Unit) {
        val item = ui.value.session ?: return
        viewModelScope.launch {
            item.session.serverId?.let { id ->
                runCatching { api.reopenSession(id) }
            }
            sessions.reopen(localId)
            onDone()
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
            val patchedRemotely = item.session.serverId?.let { serverId ->
                runCatching {
                    api.updateSession(
                        serverId,
                        SessionPatchDto(title = title, subtitle = cleanSubtitle),
                    )
                }.isSuccess
            } ?: false
            sessions.renameSession(
                localId,
                title,
                cleanSubtitle,
                markPending = !patchedRemotely,
            )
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
