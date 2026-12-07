package es.chalkin.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.SyncRepository
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.ActivityCalendarDto
import es.chalkin.app.data.remote.CompetitionDto
import es.chalkin.app.data.remote.FriendshipRequestDto
import es.chalkin.app.data.remote.SessionSummaryDto
import es.chalkin.app.data.remote.StatsDto
import es.chalkin.app.data.remote.WrappedSummaryDto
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
    val calendarCounts: Map<String, Int> = emptyMap(),
    val calendarYear: Int = LocalDate.now().year,
    val calendarMonth: Int = LocalDate.now().monthValue,
    val calendarStreak: Int = 0,
    val wrapped: WrappedSummaryDto? = null,
    val friendRequests: List<FriendshipRequestDto> = emptyList(),
    val weeklyActivity: List<WeekActivity> = emptyList(),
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

data class WeekActivity(
    val label: String,
    val sessions: Int,
    val blocks: Int,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val auth: AuthRepository,
    private val api: ChalkinApi,
    private val syncScheduler: SyncScheduler,
    private val sync: SyncRepository,
) : ViewModel() {
    private val _startedSession = MutableStateFlow<Long?>(null)
    val startedSession = _startedSession.asStateFlow()

    private data class RemoteHome(
        val stats: StatsDto? = null,
        val competitions: List<CompetitionDto> = emptyList(),
        val sessions: List<SessionSummaryDto> = emptyList(),
        val wrapped: WrappedSummaryDto? = null,
        val requests: List<FriendshipRequestDto> = emptyList(),
        val loaded: Boolean = false,
    )

    private val remote = MutableStateFlow(RemoteHome())
    private val calendar = MutableStateFlow<ActivityCalendarDto?>(null)

    val ui: StateFlow<HomeUiState> = combine(
        combine(
            sessions.sessions,
            sessions.pendingCount,
            catalog.gyms,
        ) { sessionList, pending, gymList ->
            Triple(sessionList, pending, gymList)
        },
        remote,
        calendar,
    ) { local, remoteData, calendarData ->
        val (sessionList, pending, gymList) = local
        val localCounts = sessionList.groupingBy { it.session.date }.eachCount()
        val unsyncedCounts = sessionList
            .filter { it.session.serverId == null }
            .groupingBy { it.session.date }
            .eachCount()
        val remoteCounts = remoteData.sessions.groupingBy { it.date }.eachCount()
        val counts = calendarData?.activityDays ?: if (remoteData.loaded) {
            remoteCounts.toMutableMap().apply {
                unsyncedCounts.forEach { (date, count) -> merge(date, count, Int::plus) }
            }
        } else {
            localCounts
        }
        val dates = counts.keys.mapNotNull {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }.sorted()
        val weeklyActivity = buildWeeklyActivity(sessionList)
        HomeUiState(
            username = auth.username(),
            sessions = sessionList,
            gyms = gymList,
            pending = pending,
            active = sessionList.firstOrNull { it.session.endedAt == null },
            summary = remoteData.stats,
            competitions = remoteData.competitions,
            calendarDates = dates,
            calendarCounts = counts,
            calendarYear = calendarData?.year ?: LocalDate.now().year,
            calendarMonth = calendarData?.month ?: LocalDate.now().monthValue,
            calendarStreak = calendarData?.consecutiveWeeks ?: 0,
            wrapped = remoteData.wrapped,
            friendRequests = remoteData.requests,
            weeklyActivity = weeklyActivity,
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
            loadCalendar(
                calendar.value?.year ?: LocalDate.now().year,
                calendar.value?.month ?: LocalDate.now().monthValue,
            )
            syncScheduler.enqueue()
            viewModelScope.launch { runCatching { sync.pullSessions() } }
            val summary = runCatching { api.stats() }.getOrNull()
            val competitions = runCatching { api.competitions() }.getOrDefault(emptyList())
            val allSessions = runCatching { api.sessions(limit = 100) }.getOrDefault(emptyList())
            val wrapped = runCatching { api.wrappedSummary() }.getOrNull()
            val requests = runCatching { api.friendRequests() }.getOrDefault(emptyList())
            if (summary != null || competitions.isNotEmpty() || allSessions.isNotEmpty() ||
                wrapped != null || requests.isNotEmpty()
            ) {
                remote.value = RemoteHome(
                    stats = summary,
                    competitions = competitions,
                    sessions = allSessions,
                    wrapped = wrapped,
                    requests = requests,
                    loaded = true,
                )
            }
        }
    }

    fun loadCalendar(year: Int, month: Int) {
        viewModelScope.launch {
            runCatching { api.activityCalendar(year, month) }
                .onSuccess { calendar.value = it }
        }
    }

    fun startSession(
        gymId: Int?,
        title: String? = null,
        subtitle: String? = null,
        notes: String? = null,
    ) {
        viewModelScope.launch {
            val id = sessions.startSession(
                gymId = gymId,
                activityType = if (gymId == null) "home" else "gym",
                title = title?.takeIf { it.isNotBlank() },
                subtitle = subtitle?.takeIf { it.isNotBlank() },
                notes = notes?.takeIf { it.isNotBlank() },
            )
            _startedSession.value = id
        }
    }

    fun consumeStartedSession() {
        _startedSession.value = null
    }

    private fun buildWeeklyActivity(sessions: List<SessionWithAscents>): List<WeekActivity> {
        val today = LocalDate.now()
        val currentMonday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        return (7 downTo 0).map { offset ->
            val start = currentMonday.minusWeeks(offset.toLong())
            val end = start.plusDays(6)
            val inWeek = sessions.filter {
                val date = runCatching { LocalDate.parse(it.session.date) }.getOrNull()
                date != null && !date.isBefore(start) && !date.isAfter(end)
            }
            WeekActivity(
                label = start.format(
                    java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.forLanguageTag("es"))
                ).removeSuffix("."),
                sessions = inWeek.size,
                blocks = inWeek.sumOf { item ->
                    item.ascents.count {
                        it.status == es.chalkin.app.data.local.AscentStatus.FLASH ||
                            it.status == es.chalkin.app.data.local.AscentStatus.SEND ||
                            it.status == es.chalkin.app.data.local.AscentStatus.REPEAT
                    }
                },
            )
        }
    }

    fun syncNow() {
        syncScheduler.enqueueNow()
    }

    fun acceptRequest(request: FriendshipRequestDto) {
        viewModelScope.launch {
            runCatching { api.acceptFriendRequest(request.id) }
            remote.value = remote.value.copy(
                requests = remote.value.requests.filterNot { it.id == request.id },
            )
        }
    }

    fun rejectRequest(request: FriendshipRequestDto) {
        viewModelScope.launch {
            runCatching { api.rejectFriendRequest(request.id) }
            remote.value = remote.value.copy(
                requests = remote.value.requests.filterNot { it.id == request.id },
            )
        }
    }
}
