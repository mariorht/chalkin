package es.chalkin.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Query("SELECT * FROM gyms ORDER BY id")
    fun observeGyms(): Flow<List<GymEntity>>

    @Query("SELECT * FROM gym_boards WHERE gymId = :gymId AND isActive = 1 ORDER BY id")
    fun observeBoards(gymId: Int): Flow<List<GymBoardEntity>>

    @Query("SELECT * FROM gym_boards WHERE gymId = :gymId AND isActive = 1 ORDER BY id")
    suspend fun boardsOnce(gymId: Int): List<GymBoardEntity>

    @Query("SELECT * FROM grades WHERE gymId = :gymId AND isActive = 1 ORDER BY `order`, relativeDifficulty")
    fun observeGrades(gymId: Int): Flow<List<GradeEntity>>

    @Query("SELECT * FROM grades WHERE gymId = :gymId ORDER BY `order`, relativeDifficulty")
    fun observeAllGrades(gymId: Int): Flow<List<GradeEntity>>

    @Query("SELECT * FROM grades WHERE gymId = :gymId AND isActive = 1 ORDER BY `order`, relativeDifficulty")
    suspend fun gradesOnce(gymId: Int): List<GradeEntity>

    @Query("SELECT * FROM gyms WHERE id = :id")
    suspend fun gym(id: Int): GymEntity?

    @Query("SELECT * FROM gyms WHERE id IN (:ids)")
    suspend fun gymsByIds(ids: List<Int>): List<GymEntity>

    @Query("SELECT * FROM grades WHERE id = :id")
    suspend fun grade(id: Int): GradeEntity?

    @Query("SELECT * FROM grades WHERE id IN (:ids)")
    suspend fun gradesByIds(ids: List<Int>): List<GradeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGyms(gyms: List<GymEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBoards(boards: List<GymBoardEntity>)

    @Query("DELETE FROM gym_boards WHERE gymId = :gymId")
    suspend fun clearBoards(gymId: Int)

    @Transaction
    suspend fun replaceBoards(gymId: Int, boards: List<GymBoardEntity>) {
        clearBoards(gymId)
        if (boards.isNotEmpty()) upsertBoards(boards)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGrades(grades: List<GradeEntity>)

    @Query("SELECT COUNT(*) FROM gyms")
    suspend fun gymCount(): Int
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insertSession(session: LocalSessionEntity): Long

    @Update
    suspend fun updateSession(session: LocalSessionEntity)

    @Insert
    suspend fun insertAscent(ascent: LocalAscentEntity): Long

    @Insert
    suspend fun insertExercise(exercise: LocalExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSenseReps(reps: List<LocalSenseRepEntity>)

    @Update
    suspend fun updateExercise(exercise: LocalExerciseEntity)

    @Query("DELETE FROM local_exercises WHERE localId = :localId")
    suspend fun deleteExercise(localId: Long)

    @Query("DELETE FROM local_ascents WHERE localId = :localId")
    suspend fun deleteAscent(localId: Long)

    @Query("DELETE FROM local_exercises WHERE serverId = :serverId")
    suspend fun deleteExerciseByServerId(serverId: Int)

    @Update
    suspend fun updateAscent(ascent: LocalAscentEntity)

    @Transaction
    @Query("SELECT * FROM local_sessions ORDER BY startedAt DESC")
    fun observeSessions(): Flow<List<SessionWithAscents>>

    @Transaction
    @Query("SELECT * FROM local_sessions WHERE localId = :localId")
    fun observeSession(localId: Long): Flow<SessionWithAscents?>

    @Transaction
    @Query("SELECT * FROM local_sessions WHERE localId = :localId")
    suspend fun session(localId: Long): SessionWithAscents?

    @Transaction
    @Query("SELECT * FROM local_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun activeSession(): SessionWithAscents?

    @Transaction
    @Query(
        """
        SELECT DISTINCT s.* FROM local_sessions s
        LEFT JOIN local_ascents a ON a.sessionLocalId = s.localId
        WHERE s.syncState != 'SYNCED'
           OR a.syncState != 'SYNCED'
           OR EXISTS (
               SELECT 1 FROM local_exercises e
               WHERE e.sessionLocalId = s.localId AND e.syncState != 'SYNCED'
           )
           OR EXISTS (
               SELECT 1 FROM local_sense_reps r
               WHERE r.sessionLocalId = s.localId AND r.syncState != 'SYNCED'
           )
        ORDER BY s.startedAt ASC
        """
    )
    suspend fun sessionsNeedingSync(): List<SessionWithAscents>

    @Query("SELECT COUNT(*) FROM local_sessions WHERE syncState != 'SYNCED'")
    fun observePendingSessions(): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM local_ascents a
        JOIN local_sessions s ON s.localId = a.sessionLocalId
        WHERE a.syncState != 'SYNCED'
        """
    )
    fun observePendingAscents(): Flow<Int>

    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM local_sessions WHERE syncState != 'SYNCED') +
            (SELECT COUNT(*) FROM local_ascents WHERE syncState != 'SYNCED') +
            (SELECT COUNT(*) FROM local_exercises WHERE syncState != 'SYNCED') +
            (SELECT COUNT(*) FROM local_sense_reps WHERE syncState != 'SYNCED')
        """
    )
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE local_sessions SET syncState = 'PENDING', lastError = NULL WHERE localId = :localId")
    suspend fun markSessionPending(localId: Long)

    @Query(
        """
        UPDATE local_sessions
        SET serverId = :serverId, syncState = 'SYNCED', lastError = NULL
        WHERE localId = :localId
        """
    )
    suspend fun markSessionSynced(localId: Long, serverId: Int?)

    @Query(
        """
        UPDATE local_sessions
        SET syncState = 'ERROR', lastError = :error
        WHERE localId = :localId
        """
    )
    suspend fun markSessionError(localId: Long, error: String?)

    @Query(
        """
        UPDATE local_ascents
        SET syncState = 'SYNCED', lastError = NULL
        WHERE sessionLocalId = :localId
        """
    )
    suspend fun markAscentsSynced(localId: Long)

    @Query(
        """
        UPDATE local_exercises
        SET syncState = 'SYNCED', lastError = NULL
        WHERE sessionLocalId = :localId
        """
    )
    suspend fun markExercisesSynced(localId: Long)

    @Query(
        """
        UPDATE local_sense_reps
        SET syncState = 'SYNCED'
        WHERE sessionLocalId = :localId
        """
    )
    suspend fun markSenseRepsSynced(localId: Long)

    @Query(
        """
        UPDATE local_ascents
        SET syncState = 'ERROR', lastError = :error
        WHERE sessionLocalId = :localId
        """
    )
    suspend fun markAscentsError(localId: Long, error: String?)

    @Query("SELECT serverId FROM local_sessions WHERE serverId IS NOT NULL")
    suspend fun syncedServerIds(): List<Int>

    @Query("SELECT * FROM local_sessions WHERE serverId IS NOT NULL")
    suspend fun sessionsWithServerId(): List<LocalSessionEntity>

    @Query("SELECT * FROM local_sessions WHERE serverId = :serverId LIMIT 1")
    suspend fun sessionByServerId(serverId: Int): LocalSessionEntity?

    @Query("SELECT localId FROM local_sessions WHERE serverId = :serverId LIMIT 1")
    suspend fun localIdForServerId(serverId: Int): Long?

    @Query("SELECT * FROM local_ascents WHERE sessionLocalId = :localId")
    suspend fun ascentsForSession(localId: Long): List<LocalAscentEntity>

    @Query("SELECT * FROM local_exercises WHERE sessionLocalId = :localId")
    suspend fun exercisesForSession(localId: Long): List<LocalExerciseEntity>

    @Query("SELECT serverId FROM local_ascents WHERE sessionLocalId = :localId AND serverId IS NOT NULL")
    suspend fun ascentServerIds(localId: Long): List<Int>

    @Query("SELECT clientUuid FROM local_ascents WHERE sessionLocalId = :localId")
    suspend fun ascentClientUuids(localId: Long): List<String>

    @Query("SELECT serverId FROM local_exercises WHERE sessionLocalId = :localId AND serverId IS NOT NULL")
    suspend fun exerciseServerIds(localId: Long): List<Int>

    @Query("SELECT clientUuid FROM local_exercises WHERE sessionLocalId = :localId")
    suspend fun exerciseClientUuids(localId: Long): List<String>

    @Query("DELETE FROM local_sessions WHERE localId = :localId")
    suspend fun deleteSession(localId: Long)

    @Query("DELETE FROM local_sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM local_sessions WHERE serverId = :serverId")
    suspend fun deleteSessionByServerId(serverId: Int)

    @Query("SELECT COUNT(*) FROM local_sessions")
    suspend fun sessionCount(): Int

    @Query("SELECT COUNT(*) FROM local_sessions WHERE date LIKE :yearPrefix || '%'")
    suspend fun sessionCountForYear(yearPrefix: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM local_ascents a
        JOIN local_sessions s ON s.localId = a.sessionLocalId
        WHERE s.date LIKE :yearPrefix || '%'
        AND a.status IN ('flash', 'send', 'repeat')
        """
    )
    suspend fun blockCountForYear(yearPrefix: String): Int
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts WHERE isArchived = 0 ORDER BY isSystem DESC, name")
    fun observeWorkouts(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts WHERE isArchived = 0 ORDER BY isSystem DESC, name")
    suspend fun workoutsOnce(): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observeWorkout(id: Int): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun workout(id: Int): WorkoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(workouts: List<WorkoutEntity>)

    @Query("DELETE FROM workouts")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(workouts: List<WorkoutEntity>) {
        clear()
        if (workouts.isNotEmpty()) upsert(workouts)
    }
}

@androidx.room.Database(
    entities = [
        GymEntity::class,
        GymBoardEntity::class,
        GradeEntity::class,
        WorkoutEntity::class,
        LocalSessionEntity::class,
        LocalAscentEntity::class,
        LocalExerciseEntity::class,
        LocalSenseRepEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class ChalkinDatabase : androidx.room.RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun sessionDao(): SessionDao

    companion object {
        const val NAME = "chalkin.db"

        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS workouts (
                        id INTEGER NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT,
                        prepSeconds INTEGER NOT NULL,
                        isSystem INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL,
                        sourceWorkoutId INTEGER,
                        totalSeconds INTEGER NOT NULL,
                        blocksJson TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_workouts_isSystem ON workouts (isSystem)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_workouts_isArchived ON workouts (isArchived)"
                )
                db.execSQL("ALTER TABLE local_exercises ADD COLUMN workoutId INTEGER")
                db.execSQL("ALTER TABLE local_exercises ADD COLUMN workoutBlockId INTEGER")
                db.execSQL("ALTER TABLE local_exercises ADD COLUMN workoutName TEXT")
                db.execSQL("ALTER TABLE local_exercises ADD COLUMN completedSets INTEGER")
                db.execSQL("ALTER TABLE local_exercises ADD COLUMN completedReps INTEGER")
                db.execSQL("ALTER TABLE local_exercises ADD COLUMN actualWorkSeconds INTEGER")
            }
        }

        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE gyms ADD COLUMN hasRope INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE grades ADD COLUMN discipline TEXT NOT NULL DEFAULT 'boulder'"
                )
                db.execSQL("ALTER TABLE grades ADD COLUMN boardType TEXT")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_grades_discipline ON grades (discipline)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_grades_boardType ON grades (boardType)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS gym_boards (
                        id INTEGER NOT NULL PRIMARY KEY,
                        gymId INTEGER NOT NULL,
                        boardType TEXT NOT NULL,
                        gradingSystem TEXT NOT NULL,
                        isActive INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_gym_boards_gymId ON gym_boards (gymId)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_gym_boards_gymId_boardType " +
                        "ON gym_boards (gymId, boardType)"
                )
                db.execSQL("ALTER TABLE local_ascents ADD COLUMN boardType TEXT")
                db.execSQL("ALTER TABLE local_ascents ADD COLUMN climbName TEXT")
                db.execSQL("ALTER TABLE local_ascents ADD COLUMN angle INTEGER")
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_sense_reps (
                        localId INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                        clientUuid TEXT NOT NULL,
                        exerciseLocalId INTEGER NOT NULL,
                        sessionLocalId INTEGER NOT NULL,
                        setIndex INTEGER NOT NULL,
                        repIndex INTEGER NOT NULL,
                        peakForceKg REAL,
                        meanForceKg REAL,
                        rfdKgS REAL,
                        tutS REAL,
                        durationS REAL,
                        source TEXT NOT NULL,
                        measuredAt INTEGER NOT NULL,
                        syncState TEXT NOT NULL,
                        FOREIGN KEY(exerciseLocalId) REFERENCES local_exercises(localId)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_local_sense_reps_clientUuid " +
                        "ON local_sense_reps (clientUuid)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_local_sense_reps_exerciseLocalId " +
                        "ON local_sense_reps (exerciseLocalId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_local_sense_reps_sessionLocalId " +
                        "ON local_sense_reps (sessionLocalId)"
                )
            }
        }

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_sessions ADD COLUMN subtitle TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_exercises (
                        localId INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                        clientUuid TEXT NOT NULL,
                        serverId INTEGER,
                        sessionLocalId INTEGER NOT NULL,
                        exerciseType TEXT NOT NULL,
                        sets INTEGER,
                        reps TEXT,
                        weight REAL,
                        notes TEXT,
                        protocol TEXT,
                        edgeDepthMm INTEGER,
                        hand TEXT,
                        grip TEXT,
                        addedWeightKg REAL,
                        bodyWeightKg REAL,
                        syncState TEXT NOT NULL,
                        lastError TEXT,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(sessionLocalId) REFERENCES local_sessions(localId)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_local_exercises_clientUuid " +
                        "ON local_exercises (clientUuid)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_local_exercises_sessionLocalId " +
                        "ON local_exercises (sessionLocalId)"
                )
            }
        }
    }
}
