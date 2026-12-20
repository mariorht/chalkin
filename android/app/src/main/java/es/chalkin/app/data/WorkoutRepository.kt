package es.chalkin.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import es.chalkin.app.data.local.WorkoutDao
import es.chalkin.app.data.local.WorkoutEntity
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.WorkoutBlockCreateDto
import es.chalkin.app.data.remote.WorkoutBlockDto
import es.chalkin.app.data.remote.WorkoutCreateDto
import es.chalkin.app.data.remote.WorkoutDto
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Singleton
class WorkoutRepository @Inject constructor(
    private val api: ChalkinApi,
    private val dao: WorkoutDao,
    private val json: Json,
    @ApplicationContext private val context: Context,
) {
    val workouts: Flow<List<WorkoutEntity>> = dao.observeWorkouts()

    fun workout(id: Int): Flow<WorkoutEntity?> = dao.observeWorkout(id)

    suspend fun entity(id: Int): WorkoutEntity? = dao.workout(id)

    fun blocks(entity: WorkoutEntity): List<WorkoutBlockDto> = runCatching {
        json.decodeFromString<List<WorkoutBlockDto>>(entity.blocksJson)
    }.getOrDefault(emptyList())

    suspend fun hasLocalWorkouts(): Boolean = withContext(Dispatchers.IO) {
        dao.workoutsOnce().isNotEmpty()
    }

    suspend fun refresh(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val remote = api.workouts()
            dao.clear()
            dao.upsert(remote.map { it.toEntity() })
            remote.size
        }
    }

    suspend fun remote(id: Int): WorkoutDto? = withContext(Dispatchers.IO) {
        runCatching { api.workout(id) }.getOrNull()
    }

    suspend fun dto(id: Int): WorkoutDto? = withContext(Dispatchers.IO) {
        val local = entity(id)?.let { toDto(it) }
        if (hasInternet()) {
            // When online, use the server copy (latest template), but do not
            // block the timer for long if the connection is flaky.
            val fresh = withTimeoutOrNull(2_500) { remote(id) }
            if (fresh != null) {
                dao.upsert(listOf(fresh.toEntity()))
                return@withContext fresh
            }
        }
        local ?: withTimeoutOrNull(5_000) { remote(id) }
    }

    private fun hasInternet(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun toDto(entity: WorkoutEntity): WorkoutDto = WorkoutDto(
        id = entity.id,
        name = entity.name,
        description = entity.description,
        prepSeconds = entity.prepSeconds,
        isSystem = entity.isSystem,
        isArchived = entity.isArchived,
        sourceWorkoutId = entity.sourceWorkoutId,
        totalSeconds = entity.totalSeconds,
        blocks = blocks(entity),
    )

    suspend fun create(
        name: String,
        description: String?,
        prepSeconds: Int,
        blocks: List<WorkoutBlockCreateDto>,
    ): Result<WorkoutDto> = withContext(Dispatchers.IO) {
        runCatching {
            val workout = api.createWorkout(
                WorkoutCreateDto(
                    name = name,
                    description = description,
                    prepSeconds = prepSeconds,
                    blocks = blocks,
                )
            )
            refresh()
            workout
        }
    }

    suspend fun update(
        id: Int,
        name: String,
        description: String?,
        prepSeconds: Int,
        blocks: List<WorkoutBlockCreateDto>,
    ): Result<WorkoutDto> = withContext(Dispatchers.IO) {
        runCatching {
            val workout = api.updateWorkout(
                id,
                WorkoutCreateDto(
                    name = name,
                    description = description,
                    prepSeconds = prepSeconds,
                    blocks = blocks,
                ),
            )
            refresh()
            workout
        }
    }

    suspend fun archive(id: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            api.deleteWorkout(id)
            refresh()
            Unit
        }
    }

    suspend fun duplicate(id: Int): Result<WorkoutDto> = withContext(Dispatchers.IO) {
        runCatching {
            val workout = api.duplicateWorkout(id)
            refresh()
            workout
        }
    }

    private fun WorkoutDto.toEntity(): WorkoutEntity = WorkoutEntity(
        id = id,
        name = name,
        description = description,
        prepSeconds = prepSeconds,
        isSystem = isSystem,
        isArchived = isArchived,
        sourceWorkoutId = sourceWorkoutId,
        totalSeconds = totalSeconds,
        blocksJson = json.encodeToString<List<WorkoutBlockDto>>(blocks),
    )
}
