package es.chalkin.app.data

import es.chalkin.app.data.local.SessionDao
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.data.local.SyncState
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.SyncAscentDto
import es.chalkin.app.data.remote.SyncRequestDto
import es.chalkin.app.data.remote.SyncSessionDto
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SyncOutcome(
    val synced: Int = 0,
    val failed: Int = 0,
    val error: String? = null,
)

@Singleton
class SyncRepository @Inject constructor(
    private val api: ChalkinApi,
    private val dao: SessionDao,
) {
    suspend fun syncPending(): SyncOutcome = withContext(Dispatchers.IO) {
        val pending = dao.sessionsNeedingSync()
        if (pending.isEmpty()) return@withContext SyncOutcome()

        var synced = 0
        var failed = 0
        var lastError: String? = null

        pending.chunked(50).forEach { chunk ->
            val request = SyncRequestDto(sessions = chunk.map { it.toDto() })
            val response = api.sync(request)
            val byUuid = response.results.associateBy { it.clientUuid }

            chunk.forEach { local ->
                val result = byUuid[local.session.clientUuid]
                if (result == null) {
                    failed += 1
                    lastError = "El servidor no devolvió resultado para la sesión"
                    dao.markSessionError(local.session.localId, lastError)
                    return@forEach
                }
                if (result.status == "error") {
                    failed += 1
                    lastError = result.error
                    dao.markSessionError(local.session.localId, result.error)
                    dao.markAscentsError(local.session.localId, result.error)
                } else {
                    synced += 1
                    dao.markSessionSynced(local.session.localId, result.sessionId)
                    dao.markAscentsSynced(local.session.localId)
                }
            }
        }

        SyncOutcome(synced = synced, failed = failed, error = lastError)
    }

    private fun SessionWithAscents.toDto(): SyncSessionDto {
        val newSession = session.serverId == null
        val ascents = if (newSession) {
            ascents
        } else {
            ascents.filter { it.syncState != SyncState.SYNCED }
        }
        return SyncSessionDto(
            clientUuid = session.clientUuid,
            sessionId = session.serverId,
            gymId = session.gymId,
            activityType = session.activityType,
            date = session.date,
            title = session.title,
            notes = session.notes,
            startedAt = Instant.ofEpochMilli(session.startedAt).toString(),
            endedAt = session.endedAt?.let { Instant.ofEpochMilli(it).toString() },
            ascents = ascents.map {
                SyncAscentDto(
                    clientUuid = it.clientUuid,
                    gradeId = it.gradeId,
                    status = it.status,
                    attempts = it.attempts,
                    notes = it.notes,
                    competitionId = it.competitionId,
                    competitionBlock = it.competitionBlock,
                )
            },
        )
    }
}
