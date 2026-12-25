package es.chalkin.app.data

import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.LocalAscentEntity
import es.chalkin.app.data.local.LocalExerciseEntity
import es.chalkin.app.data.local.LocalSenseRepEntity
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
        subtitle: String? = null,
        notes: String? = null,
    ): Long {
        val localId = dao.insertSession(
            LocalSessionEntity(
                clientUuid = UUID.randomUUID().toString(),
                gymId = if (activityType == "home") null else gymId,
                activityType = activityType,
                date = LocalDate.now().toString(),
                startedAt = System.currentTimeMillis(),
                title = title,
                subtitle = subtitle,
                notes = notes,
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
        boardType: String? = null,
        climbName: String? = null,
        angle: Int? = null,
        competitionId: Int? = null,
        competitionBlock: Int? = null,
    ): Long {
        val id = dao.insertAscent(
            LocalAscentEntity(
                clientUuid = UUID.randomUUID().toString(),
                sessionLocalId = sessionLocalId,
                gradeId = gradeId,
                status = status,
                attempts = attempts,
                notes = notes,
                boardType = boardType,
                climbName = climbName?.takeIf { it.isNotBlank() },
                angle = angle,
                competitionId = competitionId,
                competitionBlock = competitionBlock,
                syncState = SyncState.PENDING,
            )
        )
        dao.markSessionPending(sessionLocalId)
        syncScheduler.enqueue()
        return id
    }

    suspend fun deleteAscent(localId: Long) {
        dao.deleteAscent(localId)
    }

    suspend fun updateAscent(
        ascent: es.chalkin.app.data.local.LocalAscentEntity,
        status: String,
        attempts: Int,
        notes: String?,
        markPending: Boolean = true,
    ) {
        dao.updateAscent(
            ascent.copy(
                status = status,
                attempts = attempts,
                notes = notes?.takeIf { it.isNotBlank() },
                syncState = if (markPending) SyncState.PENDING else SyncState.SYNCED,
            )
        )
        if (markPending) {
            dao.markSessionPending(ascent.sessionLocalId)
            syncScheduler.enqueue()
        }
    }

    suspend fun reopen(localId: Long) {
        val current = dao.session(localId)?.session ?: return
        if (current.endedAt == null) return
        dao.updateSession(
            current.copy(
                endedAt = null,
                syncState = SyncState.PENDING,
                lastError = null,
            )
        )
        syncScheduler.enqueue()
    }

    suspend fun addExercise(
        sessionLocalId: Long,
        exerciseType: String,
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
        workoutId: Int? = null,
        workoutBlockId: Int? = null,
        workoutName: String? = null,
        completedSets: Int? = null,
        completedReps: Int? = null,
        actualWorkSeconds: Int? = null,
    ): Long {
        val id = dao.insertExercise(
            LocalExerciseEntity(
                clientUuid = UUID.randomUUID().toString(),
                sessionLocalId = sessionLocalId,
                exerciseType = exerciseType,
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
                workoutId = workoutId,
                workoutBlockId = workoutBlockId,
                workoutName = workoutName,
                completedSets = completedSets,
                completedReps = completedReps,
                actualWorkSeconds = actualWorkSeconds,
                syncState = SyncState.PENDING,
            )
        )
        dao.markSessionPending(sessionLocalId)
        syncScheduler.enqueue()
        return id
    }

    suspend fun addSenseReps(
        sessionLocalId: Long,
        exerciseLocalId: Long,
        reps: List<SenseRepInput>,
    ) {
        if (reps.isEmpty()) return
        dao.insertSenseReps(
            reps.map { rep ->
                LocalSenseRepEntity(
                    clientUuid = UUID.randomUUID().toString(),
                    exerciseLocalId = exerciseLocalId,
                    sessionLocalId = sessionLocalId,
                    setIndex = rep.setIndex,
                    repIndex = rep.repIndex,
                    peakForceKg = rep.peakForceKg,
                    meanForceKg = rep.meanForceKg,
                    rfdKgS = rep.rfdKgS,
                    tutS = rep.tutS,
                    durationS = rep.durationS,
                    measuredAt = rep.measuredAt,
                    syncState = SyncState.PENDING,
                )
            }
        )
        dao.markSessionPending(sessionLocalId)
        syncScheduler.enqueue()
    }

    suspend fun deleteExercise(localId: Long) {
        dao.deleteExercise(localId)
    }

    suspend fun updateExercise(
        exercise: LocalExerciseEntity,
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
        markPending: Boolean = true,
    ) {
        dao.updateExercise(
            exercise.copy(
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
                syncState = if (markPending) SyncState.PENDING else SyncState.SYNCED,
            )
        )
        if (markPending) {
            dao.markSessionPending(exercise.sessionLocalId)
            syncScheduler.enqueue()
        }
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

    suspend fun localIdForServerId(serverId: Int): Long? = dao.localIdForServerId(serverId)

    suspend fun delete(localId: Long) {
        dao.deleteSession(localId)
    }

    suspend fun clearAll() {
        dao.clearSessions()
    }

    suspend fun renameSession(
        localId: Long,
        title: String,
        subtitle: String? = null,
        markPending: Boolean = true,
    ) {
        val current = dao.session(localId)?.session ?: return
        dao.updateSession(
            current.copy(
                title = title,
                subtitle = subtitle,
                syncState = if (markPending) SyncState.PENDING else current.syncState,
            )
        )
        if (markPending) {
            syncScheduler.enqueue()
        }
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
