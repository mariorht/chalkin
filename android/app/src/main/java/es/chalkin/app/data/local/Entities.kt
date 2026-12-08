package es.chalkin.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

object SyncState {
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
    const val ERROR = "ERROR"
}

object AscentStatus {
    const val FLASH = "flash"
    const val SEND = "send"
    const val REPEAT = "repeat"
    const val PROJECT = "project"
    const val ATTEMPT = "attempt"

    val labels = listOf(FLASH, SEND, REPEAT, PROJECT, ATTEMPT)
}

@Entity(tableName = "gyms")
data class GymEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val location: String?,
    val gradingSystemType: String?,
    val isVerified: Boolean,
    val hasRope: Boolean = false,
)

@Entity(
    tableName = "gym_boards",
    indices = [Index("gymId"), Index(value = ["gymId", "boardType"], unique = true)],
)
data class GymBoardEntity(
    @PrimaryKey val id: Int,
    val gymId: Int,
    val boardType: String,
    val gradingSystem: String,
    val isActive: Boolean = true,
)

@Entity(
    tableName = "grades",
    indices = [Index("gymId"), Index("discipline"), Index("boardType")],
)
data class GradeEntity(
    @PrimaryKey val id: Int,
    val gymId: Int,
    val label: String,
    val colorHex: String?,
    val relativeDifficulty: Double,
    val order: Int,
    val isActive: Boolean,
    val discipline: String = "boulder",
    val boardType: String? = null,
)

@Entity(
    tableName = "local_sessions",
    indices = [
        Index(value = ["clientUuid"], unique = true),
        Index("endedAt"),
        Index("syncState"),
    ],
)
data class LocalSessionEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val clientUuid: String,
    val serverId: Int? = null,
    val gymId: Int?,
    val activityType: String,
    val date: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val notes: String? = null,
    val syncState: String = SyncState.PENDING,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "local_ascents",
    foreignKeys = [
        ForeignKey(
            entity = LocalSessionEntity::class,
            parentColumns = ["localId"],
            childColumns = ["sessionLocalId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("sessionLocalId"),
        Index(value = ["clientUuid"], unique = true),
    ],
)
data class LocalAscentEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val clientUuid: String,
    val serverId: Int? = null,
    val sessionLocalId: Long,
    val gradeId: Int,
    val status: String = AscentStatus.SEND,
    val attempts: Int = 1,
    val notes: String? = null,
    val boardType: String? = null,
    val climbName: String? = null,
    val angle: Int? = null,
    val competitionId: Int? = null,
    val competitionBlock: Int? = null,
    val syncState: String = SyncState.PENDING,
    val lastError: String? = null,
)

@Entity(
    tableName = "workouts",
    indices = [Index("isSystem"), Index("isArchived")],
)
data class WorkoutEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val description: String?,
    val prepSeconds: Int,
    val isSystem: Boolean,
    val isArchived: Boolean,
    val sourceWorkoutId: Int?,
    val totalSeconds: Int,
    val blocksJson: String,
)

@Entity(
    tableName = "local_exercises",
    foreignKeys = [
        ForeignKey(
            entity = LocalSessionEntity::class,
            parentColumns = ["localId"],
            childColumns = ["sessionLocalId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("sessionLocalId"),
        Index(value = ["clientUuid"], unique = true),
    ],
)
data class LocalExerciseEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val clientUuid: String,
    val serverId: Int? = null,
    val sessionLocalId: Long,
    val exerciseType: String,
    val sets: Int? = null,
    val reps: String? = null,
    val weight: Double? = null,
    val notes: String? = null,
    val protocol: String? = null,
    val edgeDepthMm: Int? = null,
    val hand: String? = null,
    val grip: String? = null,
    val addedWeightKg: Double? = null,
    val bodyWeightKg: Double? = null,
    val workoutId: Int? = null,
    val workoutBlockId: Int? = null,
    val workoutName: String? = null,
    val completedSets: Int? = null,
    val completedReps: Int? = null,
    val actualWorkSeconds: Int? = null,
    val syncState: String = SyncState.PENDING,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "local_sense_reps",
    foreignKeys = [
        ForeignKey(
            entity = LocalExerciseEntity::class,
            parentColumns = ["localId"],
            childColumns = ["exerciseLocalId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["clientUuid"], unique = true),
        Index("exerciseLocalId"),
        Index("sessionLocalId"),
    ],
)
data class LocalSenseRepEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val clientUuid: String,
    val exerciseLocalId: Long,
    val sessionLocalId: Long,
    val setIndex: Int = 1,
    val repIndex: Int = 1,
    val peakForceKg: Double? = null,
    val meanForceKg: Double? = null,
    val rfdKgS: Double? = null,
    val tutS: Double? = null,
    val durationS: Double? = null,
    val source: String = "sense",
    val measuredAt: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING,
)

data class SessionWithAscents(
    @Embedded val session: LocalSessionEntity,
    @Relation(parentColumn = "localId", entityColumn = "sessionLocalId")
    val ascents: List<LocalAscentEntity>,
    @Relation(parentColumn = "localId", entityColumn = "sessionLocalId")
    val exercises: List<LocalExerciseEntity> = emptyList(),
    @Relation(parentColumn = "localId", entityColumn = "sessionLocalId")
    val senseReps: List<LocalSenseRepEntity> = emptyList(),
)

data class LocalStats(
    val sessions: Int = 0,
    val blocks: Int = 0,
)
