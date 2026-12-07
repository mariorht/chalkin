package es.chalkin.app.data

import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.LocalAscentEntity
import es.chalkin.app.data.local.LocalSessionEntity
import es.chalkin.app.data.local.LocalStats
import es.chalkin.app.data.local.SessionDao
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.data.local.SyncState
import es.chalkin.app.sync.SyncScheduler
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class SessionRepository @Inject constructor(
    private val dao: SessionDao,
    private val syncScheduler: SyncScheduler,
) {
    val sessions: Flow<List<SessionWithAscents>> = dao.observeSessions()
    val pendingCount: Flow<Int> = dao.observePendingCount()

    fun observeSession(localId: Long): Flow<SessionWithAscents?> = dao.observeSession(localId)

    suspend fun session(localId: Long): SessionWithAscents? = dao.session(localId)

    suspend fun activeSession(): SessionWithAscents? = dao.activeSession()

    suspend fun startSession(
        gymId: Int?,
        activityType: String,
        title: String? = null,
    ): Long {
        val localId = dao.insertSession(
            LocalSessionEntity(
                clientUuid = UUID.randomUUID().toString(),
                gymId = if (activityType == "home") null else gymId,
                activityType = activityType,
                date = LocalDate.now().toString(),
                startedAt = System.currentTimeMillis(),
                title = title,
                syncState = SyncState.PENDING,
            )
        )
        syncScheduler.enqueue()
        return localId
    }

    suspend fun addAscent(
        sessionLocalId: Long,
        gradeId: Int,
        status: String = AscentStatus.SEND,
        attempts: Int = 1,
        notes: String? = null,
    ): Long {
        val id = dao.insertAscent(
            LocalAscentEntity(
                clientUuid = UUID.randomUUID().toString(),
                sessionLocalId = sessionLocalId,
                gradeId = gradeId,
                status = status,
                attempts = attempts,
                notes = notes,
                syncState = SyncState.PENDING,
            )
        )
        dao.markSessionPending(sessionLocalId)
        syncScheduler.enqueue()
        return id
    }

    suspend fun finishSession(localId: Long) {
        val current = dao.session(localId)?.session ?: return
        if (current.endedAt != null) return
        dao.updateSession(
            current.copy(
                endedAt = System.currentTimeMillis(),
                syncState = SyncState.PENDING,
                lastError = null,
            )
        )
        syncScheduler.enqueue()
    }

    suspend fun delete(localId: Long) {
        dao.deleteSession(localId)
    }

    suspend fun renameSession(localId: Long, title: String) {
        val current = dao.session(localId)?.session ?: return
        dao.updateSession(current.copy(title = title))
    }

    suspend fun markPending(localId: Long) {
        dao.markSessionPending(localId)
    }

    suspend fun statsForYear(year: Int): LocalStats {
        val prefix = year.toString()
        return LocalStats(
            sessions = dao.sessionCountForYear(prefix),
            blocks = dao.blockCountForYear(prefix),
        )
    }

    suspend fun totalSessions(): Int = dao.sessionCount()
}
