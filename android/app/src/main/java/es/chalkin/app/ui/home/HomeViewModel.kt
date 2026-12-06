package es.chalkin.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.CompetitionDto
import es.chalkin.app.data.remote.FeedItemDto
import es.chalkin.app.data.remote.StatsDto
import es.chalkin.app.sync.SyncScheduler
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val username: String? = null,
    val sessions: List<SessionWithAscents> = emptyList(),
    val gyms: List<GymEntity> = emptyList(),
    val pending: Int = 0,
    val active: SessionWithAscents? = null,
    val summary: StatsDto? = null,
    val competitions: List<CompetitionDto> = emptyList(),
    val calendarDates: List<LocalDate> = emptyList(),
) {
    fun gymName(gymId: Int?): String =
        gyms.firstOrNull { it.id == gymId }?.name ?: "Entrenamiento en casa"

    val totalSessions: Int
        get() = summary?.totalSessions ?: sessions.size

    val sendsThisWeek: Int
        get() = summary?.sendsThisWeek ?: 0

    val flashesThisWeek: Int
        get() = summary?.flashesThisWeek ?: 0

    val maxGrade: String
        get() = summary?.maxGradeLabel ?: summary?.maxGradeEver ?: "—"
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val auth: AuthRepository,
    private val api: ChalkinApi,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {
    private val _startedSession = MutableStateFlow<Long?>(null)
    val startedSession = _startedSession.asStateFlow()

    private data class RemoteHome(
        val stats: StatsDto? = null,
        val competitions: List<CompetitionDto> = emptyList(),
        val dates: List<LocalDate> = emptyList(),
    )

    private val remote = MutableStateFlow(RemoteHome())

    val ui: StateFlow<HomeUiState> = combine(
        combine(
            sessions.sessions,
            sessions.pendingCount,
            catalog.gyms,
        ) { sessionList, pending, gymList ->
            Triple(sessionList, pending, gymList)
        },
        remote,
    ) { local, remoteData ->
        val (sessionList, pending, gymList) = local
        val localDates = sessionList.mapNotNull {
            runCatching { LocalDate.parse(it.session.date) }.getOrNull()
        }
        HomeUiState(
            username = auth.username(),
            sessions = sessionList,
            gyms = gymList,
            pending = pending,
            active = sessionList.firstOrNull { it.session.endedAt == null },
            summary = remoteData.stats,
            competitions = remoteData.competitions,
            calendarDates = (localDates + remoteData.dates).distinct().sorted(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(username = auth.username()),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            auth.refreshProfile()
            catalog.refresh()
            syncScheduler.enqueue()
            try {
                val summary = api.stats()
                val competitions = api.competitions()
                val feed = api.feed()
                remote.value = RemoteHome(
                    stats = summary,
                    competitions = competitions,
                    dates = feed.items
                        .filter { it.isOwn }
                        .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() },
                )
            } catch (_: Exception) {
                // Offline: keep the cached local data and the last summary.
            }
        }
    }

    fun startSession(gymId: Int?) {
        viewModelScope.launch {
            val id = sessions.startSession(
                gymId = gymId,
                activityType = if (gymId == null) "home" else "gym",
            )
            _startedSession.value = id
        }
    }

    fun consumeStartedSession() {
        _startedSession.value = null
    }

    fun syncNow() {
        syncScheduler.enqueueNow()
    }
}
