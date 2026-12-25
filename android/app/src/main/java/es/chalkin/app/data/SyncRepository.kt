package es.chalkin.app.data

import es.chalkin.app.data.local.LocalAscentEntity
import es.chalkin.app.data.local.LocalExerciseEntity
import es.chalkin.app.data.local.LocalSenseRepEntity
import es.chalkin.app.data.local.LocalSessionEntity
import es.chalkin.app.data.local.SessionDao
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.data.local.SyncState
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.SyncAscentDto
import es.chalkin.app.data.remote.SyncExerciseDto
import es.chalkin.app.data.remote.SyncRequestDto
import es.chalkin.app.data.remote.SyncSenseRepDto
import es.chalkin.app.data.remote.SyncSessionDto
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val syncMutex = Mutex()

    suspend fun syncPending(): SyncOutcome = syncMutex.withLock {
        withContext(Dispatchers.IO) {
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
                        dao.markExercisesSynced(local.session.localId)
                        dao.markSenseRepsSynced(local.session.localId)
                    }
                }
            }

            SyncOutcome(synced = synced, failed = failed, error = lastError)
        }
    }

    /**
     * Downloads the user's sessions from the server and reconciles synced rows.
     * Uses batched local lookups and a mutex so pulls never race an in-flight push.
     */
    suspend fun pullSessions(limit: Int = 100): Int = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val remote = api.sessions(limit = limit)
            val localByServerId = dao.sessionsWithServerId()
                .mapNotNull { entity -> entity.serverId?.let { it to entity } }
                .toMap()
            var imported = 0
            remote.forEach { summary ->
                val local = localByServerId[summary.id]
                if (local != null) {
                    if (local.syncState == SyncState.SYNCED) {
                        val remoteEnded = parseServerTime(summary.endedAt)
                        val endedChanged = local.endedAt != remoteEnded
                        val titleChanged = local.title != summary.title
                        val subtitleChanged = local.subtitle != summary.subtitle
                        val notesChanged = local.notes != summary.notes
                        val localAscentCount = dao.ascentClientUuids(local.localId).size
                        val ascentsChanged = localAscentCount != summary.totalAscents
                        if (endedChanged || titleChanged || subtitleChanged || notesChanged || ascentsChanged) {
                            val detail = runCatching { api.session(summary.id) }.getOrNull()
                            if (detail != null) {
                                dao.updateSession(
                                    local.copy(
                                        endedAt = parseServerTime(detail.endedAt),
                                        title = detail.title,
                                        subtitle = detail.subtitle,
                                        notes = detail.notes,
                                    )
                                )
                                importChildren(local.localId, detail, reconcileDeletes = true)
                            }
                        }
                    }
                    return@forEach
                }
                val detail = runCatching { api.session(summary.id) }.getOrNull() ?: return@forEach
                val started = parseServerTime(detail.startedAt) ?: return@forEach
                val localId = dao.insertSession(
                    LocalSessionEntity(
                        clientUuid = "server-${detail.id}",
                        serverId = detail.id,
                        gymId = detail.gymId,
                        activityType = detail.activityType,
                        date = detail.date,
                        startedAt = started,
                        endedAt = parseServerTime(detail.endedAt),
                        title = detail.title,
                        subtitle = detail.subtitle,
                        notes = detail.notes,
                        syncState = SyncState.SYNCED,
                    )
                )
                importChildren(localId, detail, reconcileDeletes = false)
                imported += 1
            }
            imported
        }
    }

    private suspend fun importChildren(
        localId: Long,
        detail: es.chalkin.app.data.remote.SessionDetailDto,
        reconcileDeletes: Boolean = false,
    ) {
        val localAscents = dao.ascentsForSession(localId)
        val ascentsByServerId = localAscents.mapNotNull { a -> a.serverId?.let { it to a } }.toMap()
        val ascentsByUuid = localAscents.associateBy { it.clientUuid }
        val remoteAscentIds = detail.ascents.map { it.id }.toSet()

        detail.ascents.forEach { ascent ->
            val existing = ascentsByServerId[ascent.id]
                ?: ascent.clientUuid?.let { ascentsByUuid[it] }
            if (existing == null) {
                dao.insertAscent(
                    LocalAscentEntity(
                        clientUuid = ascent.clientUuid ?: "server-ascent-${ascent.id}",
                        serverId = ascent.id,
                        sessionLocalId = localId,
                        gradeId = ascent.gradeId,
                        status = ascent.status,
                        attempts = ascent.attempts,
                        notes = ascent.notes,
                        boardType = ascent.boardType,
                        climbName = ascent.climbName,
                        angle = ascent.angle,
                        competitionId = ascent.competitionId,
                        competitionBlock = ascent.competitionBlock,
                        syncState = SyncState.SYNCED,
                    )
                )
            } else if (existing.syncState == SyncState.SYNCED) {
                val updated = existing.copy(
                    serverId = ascent.id,
                    gradeId = ascent.gradeId,
                    status = ascent.status,
                    attempts = ascent.attempts,
                    notes = ascent.notes,
                    boardType = ascent.boardType,
                    climbName = ascent.climbName,
                    angle = ascent.angle,
                    competitionId = ascent.competitionId,
                    competitionBlock = ascent.competitionBlock,
                )
                if (updated != existing) {
                    dao.updateAscent(updated)
                }
            }
        }
        if (reconcileDeletes) {
            localAscents
                .filter { it.syncState == SyncState.SYNCED && it.serverId != null && it.serverId !in remoteAscentIds }
                .forEach { dao.deleteAscent(it.localId) }
        }

        val localExercises = dao.exercisesForSession(localId)
        val exercisesByServerId = localExercises.mapNotNull { e -> e.serverId?.let { it to e } }.toMap()
        val exercisesByUuid = localExercises.associateBy { it.clientUuid }
        val remoteExerciseIds = detail.exercises.map { it.id }.toSet()

        detail.exercises.forEach { exercise ->
            val existing = exercisesByServerId[exercise.id]
                ?: exercise.clientUuid?.let { exercisesByUuid[it] }
            if (existing == null) {
                val exerciseLocalId = dao.insertExercise(
                    LocalExerciseEntity(
                        clientUuid = exercise.clientUuid ?: "server-exercise-${exercise.id}",
                        serverId = exercise.id,
                        sessionLocalId = localId,
                        exerciseType = exercise.exerciseType,
                        sets = exercise.sets,
                        reps = exercise.reps,
                        weight = exercise.weight,
                        notes = exercise.notes,
                        protocol = exercise.protocol,
                        edgeDepthMm = exercise.edgeDepthMm,
                        hand = exercise.hand,
                        grip = exercise.grip,
                        addedWeightKg = exercise.addedWeightKg,
                        bodyWeightKg = exercise.bodyWeightKg,
                        workoutId = exercise.workoutId,
                        workoutBlockId = exercise.workoutBlockId,
                        workoutName = exercise.workoutName,
                        completedSets = exercise.completedSets,
                        completedReps = exercise.completedReps,
                        actualWorkSeconds = exercise.actualWorkSeconds,
                        syncState = SyncState.SYNCED,
                    )
                )
                if (exercise.senseReps.isNotEmpty()) {
                    dao.insertSenseReps(
                        exercise.senseReps.map { rep ->
                            LocalSenseRepEntity(
                                clientUuid = "server-rep-${exercise.id}-${rep.setIndex}-${rep.repIndex}-${rep.measuredAt}",
                                exerciseLocalId = exerciseLocalId,
                                sessionLocalId = localId,
                                setIndex = rep.setIndex,
                                repIndex = rep.repIndex,
                                peakForceKg = rep.peakForceKg,
                                meanForceKg = rep.meanForceKg,
                                rfdKgS = rep.rfdKgS,
                                tutS = rep.tutS,
                                durationS = rep.durationS,
                                measuredAt = parseServerTime(rep.measuredAt) ?: System.currentTimeMillis(),
                                syncState = SyncState.SYNCED,
                            )
                        }
                    )
                }
            } else if (existing.syncState == SyncState.SYNCED) {
                val updated = existing.copy(
                    serverId = exercise.id,
                    exerciseType = exercise.exerciseType,
                    sets = exercise.sets,
                    reps = exercise.reps,
                    weight = exercise.weight,
                    notes = exercise.notes,
                    protocol = exercise.protocol,
                    edgeDepthMm = exercise.edgeDepthMm,
                    hand = exercise.hand,
                    grip = exercise.grip,
                    addedWeightKg = exercise.addedWeightKg,
                    bodyWeightKg = exercise.bodyWeightKg,
                    workoutId = exercise.workoutId,
                    workoutBlockId = exercise.workoutBlockId,
                    workoutName = exercise.workoutName,
                    completedSets = exercise.completedSets,
                    completedReps = exercise.completedReps,
                    actualWorkSeconds = exercise.actualWorkSeconds,
                )
                if (updated != existing) {
                    dao.updateExercise(updated)
                }
            }
        }
        if (reconcileDeletes) {
            localExercises
                .filter { it.syncState == SyncState.SYNCED && it.serverId != null && it.serverId !in remoteExerciseIds }
                .forEach { dao.deleteExercise(it.localId) }
        }
    }

    private fun parseServerTime(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            LocalDateTime.parse(value).toInstant(ZoneOffset.UTC).toEpochMilli()
        }.recoverCatching {
            Instant.parse(value).toEpochMilli()
        }.getOrNull()
    }

    private fun SessionWithAscents.toDto(): SyncSessionDto {
        val newSession = session.serverId == null
        val ascents = if (newSession) {
            ascents
        } else {
            ascents.filter { it.syncState != SyncState.SYNCED }
        }
        val repsByExercise = senseReps.groupBy { it.exerciseLocalId }
        val exercises = if (newSession) {
            exercises
        } else {
            exercises.filter {
                it.syncState != SyncState.SYNCED ||
                    repsByExercise[it.localId]?.any { rep -> rep.syncState != SyncState.SYNCED } == true
            }
        }
        return SyncSessionDto(
            clientUuid = session.clientUuid,
            sessionId = session.serverId,
            gymId = session.gymId,
            activityType = session.activityType,
            date = session.date,
            title = session.title,
            subtitle = session.subtitle,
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
                    boardType = it.boardType,
                    climbName = it.climbName,
                    angle = it.angle,
                    competitionId = it.competitionId,
                    competitionBlock = it.competitionBlock,
                )
            },
            exercises = exercises.map {
                SyncExerciseDto(
                    clientUuid = it.clientUuid,
                    exerciseType = it.exerciseType,
                    sets = it.sets,
                    reps = it.reps,
                    weight = it.weight,
                    notes = it.notes,
                    protocol = it.protocol,
                    edgeDepthMm = it.edgeDepthMm,
                    hand = it.hand,
                    grip = it.grip,
                    addedWeightKg = it.addedWeightKg,
                    bodyWeightKg = it.bodyWeightKg,
                    workoutId = it.workoutId,
                    workoutBlockId = it.workoutBlockId,
                    workoutName = it.workoutName,
                    completedSets = it.completedSets,
                    completedReps = it.completedReps,
                    actualWorkSeconds = it.actualWorkSeconds,
                    senseReps = repsByExercise[it.localId].orEmpty().map { rep ->
                        SyncSenseRepDto(
                            clientUuid = rep.clientUuid,
                            setIndex = rep.setIndex,
                            repIndex = rep.repIndex,
                            peakForceKg = rep.peakForceKg,
                            meanForceKg = rep.meanForceKg,
                            rfdKgS = rep.rfdKgS,
                            tutS = rep.tutS,
                            durationS = rep.durationS,
                            measuredAt = Instant.ofEpochMilli(rep.measuredAt).toString(),
                        )
                    },
                )
            },
        )
    }
}
