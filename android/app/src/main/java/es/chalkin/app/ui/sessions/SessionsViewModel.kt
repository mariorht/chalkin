package es.chalkin.app.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthStore
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.SyncRepository
import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.data.remote.FeedItemDto
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionRowUi(
    val localId: Long,
    val dto: FeedItemDto,
)

@HiltViewModel
class SessionsViewModel @Inject constructor(
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val sync: SyncRepository,
    private val api: es.chalkin.app.data.remote.ChalkinApi,
    authStore: AuthStore,
) : ViewModel() {
    val username: String = authStore.username() ?: ""

    private val _error = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init {
        viewModelScope.launch {
            runCatching { sync.pullSessions() }
                .onFailure { _error.value = "No se pudieron descargar las sesiones." }
        }
    }

    fun delete(row: SessionRowUi) {
        viewModelScope.launch {
            if (row.dto.sessionId > 0) {
                val result = runCatching { api.deleteSession(row.dto.sessionId) }
                if (result.isFailure) {
                    _error.value = "No se pudo borrar la sesión. Inténtalo de nuevo."
                    return@launch
                }
            }
            sessions.delete(row.localId)
        }
    }

    fun clearError() {
        _error.value = null
    }

    val rows: StateFlow<List<SessionRowUi>> = sessions.sessions
        .map { items ->
            val gymIds = items.mapNotNull { it.session.gymId }
            val gradeIds = items.flatMap { s -> s.ascents.map { it.gradeId } }
            val gymsById = catalog.gymsByIds(gymIds)
            val gradesById = catalog.gradesByIds(gradeIds)
            items.map { SessionRowUi(it.session.localId, toDto(it, gymsById, gradesById)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private fun toDto(
        item: SessionWithAscents,
        gymsById: Map<Int, es.chalkin.app.data.local.GymEntity>,
        gradeById: Map<Int, es.chalkin.app.data.local.GradeEntity>,
    ): FeedItemDto {
        val session = item.session
        val gym = session.gymId?.let { gymsById[it] }
        fun disciplineOf(gradeId: Int): String =
            gradeById[gradeId]?.discipline?.takeIf { it.isNotBlank() } ?: "boulder"
        val boulder = item.ascents.filter { disciplineOf(it.gradeId) == "boulder" }
        val ropeCount = item.ascents.count { disciplineOf(it.gradeId) == "rope" }
        val boardCount = item.ascents.count { disciplineOf(it.gradeId) == "board" }
        val maxBoulder = boulder
            .mapNotNull { gradeById[it.gradeId] }
            .maxByOrNull { it.relativeDifficulty }
        val zone = ZoneId.systemDefault()
        val startedAt = Instant.ofEpochMilli(session.startedAt).atZone(zone).toLocalDateTime().toString()
        val endedAt = session.endedAt?.let {
            Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime().toString()
        }
        return FeedItemDto(
            sessionId = session.serverId ?: -session.localId.toInt(),
            userId = 0,
            username = username,
            gymName = gym?.name ?: if (session.activityType == "home") "En casa" else null,
            title = session.title,
            subtitle = session.subtitle,
            date = session.date,
            startedAt = startedAt,
            endedAt = endedAt,
            totalAscents = item.ascents.size,
            flashes = item.ascents.count { it.status == AscentStatus.FLASH },
            sends = item.ascents.count {
                it.status == AscentStatus.FLASH ||
                    it.status == AscentStatus.SEND ||
                    it.status == AscentStatus.REPEAT
            },
            maxGradeLabel = maxBoulder?.label,
            boulderAscents = boulder.size,
            ropeAscents = ropeCount,
            boardAscents = boardCount,
            maxBoulderGrade = maxBoulder?.label,
            isOwn = true,
        )
    }
}
