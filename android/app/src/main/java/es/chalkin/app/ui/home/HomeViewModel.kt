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
    val isAdmin: Boolean = false,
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

    val ropeTotal: Int
        get() = summary?.ropeStats?.totalAscents ?: 0

    val boardTotal: Int
        get() = summary?.boardStats?.totalAscents ?: 0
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
        val isAdmin: Boolean = false,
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
        val weeklyActivity = buildWeeklyActivity(
            localSessions = sessionList,
            remoteSessions = remoteData.sessions,
            remoteLoaded = remoteData.loaded,
        )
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
            isAdmin = remoteData.isAdmin,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(username = auth.username()),
    )

    private var refreshJob: kotlinx.coroutines.Job? = null

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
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
            val isAdmin = runCatching { api.adminMe() }.isSuccess
            if (summary != null || competitions.isNotEmpty() || allSessions.isNotEmpty() ||
                wrapped != null || requests.isNotEmpty() || isAdmin
            ) {
                remote.value = RemoteHome(
                    stats = summary,
                    competitions = competitions,
                    sessions = allSessions,
                    wrapped = wrapped,
                    requests = requests,
                    isAdmin = isAdmin,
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

    /**
     * Weekly totals for the activity chart. Mirrors the web: the server's
     * sessions are the source of truth and local sessions that have not been
     * synced yet are added on top, so the chart also works offline.
     */
    private fun buildWeeklyActivity(
        localSessions: List<SessionWithAscents>,
        remoteSessions: List<SessionSummaryDto>,
        remoteLoaded: Boolean,
    ): List<WeekActivity> {
        val today = LocalDate.now()
        val currentMonday = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(
                java.time.DayOfWeek.MONDAY
            )
        )
        val perDay = mutableMapOf<LocalDate, Pair<Int, Int>>()
        fun add(date: LocalDate?, sessions: Int, blocks: Int) {
            if (date == null) return
            val current = perDay[date] ?: (0 to 0)
            perDay[date] = (current.first + sessions) to (current.second + blocks)
        }

        if (remoteLoaded) {
            remoteSessions.forEach { session ->
                add(
                    runCatching { LocalDate.parse(session.date) }.getOrNull(),
                    sessions = 1,
                    blocks = session.totalAscents,
                )
            }
            localSessions.filter { it.session.serverId == null }.forEach { item ->
                add(
                    runCatching { LocalDate.parse(item.session.date) }.getOrNull(),
                    sessions = 1,
                    blocks = item.ascents.size,
                )
            }
        } else {
            localSessions.forEach { item ->
                add(
                    runCatching { LocalDate.parse(item.session.date) }.getOrNull(),
                    sessions = 1,
                    blocks = item.ascents.size,
                )
            }
        }

        return (7 downTo 0).map { offset ->
            val start = currentMonday.minusWeeks(offset.toLong())
            val end = start.plusDays(6)
            val totals = perDay.entries
                .filter { !it.key.isBefore(start) && !it.key.isAfter(end) }
                .fold(0 to 0) { acc, entry ->
                    (acc.first + entry.value.first) to (acc.second + entry.value.second)
                }
            WeekActivity(
                label = start.format(
                    java.time.format.DateTimeFormatter.ofPattern(
                        "d/M",
                        java.util.Locale.forLanguageTag("es"),
                    )
                ),
                sessions = totals.first,
                blocks = totals.second,
            )
        }
    }

    fun syncNow() {
        syncScheduler.enqueueNow()
    }

    fun acceptRequest(request: FriendshipRequestDto) {
        viewModelScope.launch {
            runCatching { api.acceptFriendRequest(request.id) }
                .onSuccess {
                    remote.value = remote.value.copy(
                        requests = remote.value.requests.filterNot { it.id == request.id },
                    )
                }
        }
    }

    fun rejectRequest(request: FriendshipRequestDto) {
        viewModelScope.launch {
            runCatching { api.rejectFriendRequest(request.id) }
                .onSuccess {
                    remote.value = remote.value.copy(
                        requests = remote.value.requests.filterNot { it.id == request.id },
                    )
                }
        }
    }
}
