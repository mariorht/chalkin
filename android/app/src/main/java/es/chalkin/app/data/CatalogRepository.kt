package es.chalkin.app.data

import es.chalkin.app.data.local.CatalogDao
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.GymBoardEntity
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.data.remote.ChalkinApi
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@Singleton
class CatalogRepository @Inject constructor(
    private val api: ChalkinApi,
    private val dao: CatalogDao,
) {
    val gyms: Flow<List<GymEntity>> = dao.observeGyms()

    fun grades(gymId: Int): Flow<List<GradeEntity>> = dao.observeGrades(gymId)

    fun allGrades(gymId: Int): Flow<List<GradeEntity>> = dao.observeAllGrades(gymId)

    fun boards(gymId: Int): Flow<List<GymBoardEntity>> = dao.observeBoards(gymId)

    suspend fun refresh(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val remoteGyms = api.gyms()
            dao.upsertGyms(
                remoteGyms.map {
                    GymEntity(
                        id = it.id,
                        name = it.name,
                        location = it.location,
                        gradingSystemType = it.gradingSystemType,
                        isVerified = it.isVerified,
                        hasRope = it.hasRope,
                    )
                }
            )

            var withGrades = 0
            remoteGyms.forEach { gym ->
                try {
                    val detail = api.gym(gym.id, "all")
                    dao.upsertGrades(
                        detail.grades.map {
                            GradeEntity(
                                id = it.id,
                                gymId = it.gymId,
                                label = it.label,
                                colorHex = it.colorHex,
                                relativeDifficulty = it.relativeDifficulty,
                                order = it.order,
                                isActive = it.isActive,
                                discipline = it.discipline,
                                boardType = it.boardType,
                            )
                        }
                    )
                    dao.clearBoards(gym.id)
                    dao.upsertBoards(
                        detail.boards.map {
                            GymBoardEntity(
                                id = it.id,
                                gymId = it.gymId,
                                boardType = it.boardType,
                                gradingSystem = it.gradingSystem,
                                isActive = it.isActive,
                            )
                        }
                    )
                    withGrades += 1
                } catch (_: Exception) {
                    // Keep the basic gym; another refresh will bring its grades.
                }
            }
            Result.success(withGrades)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun gym(id: Int): GymEntity? = dao.gym(id)

    suspend fun gymsByIds(ids: Collection<Int>): Map<Int, GymEntity> {
        val unique = ids.distinct()
        if (unique.isEmpty()) return emptyMap()
        return unique.chunked(500).flatMap { dao.gymsByIds(it) }.associateBy { it.id }
    }

    suspend fun gradesOnce(gymId: Int): List<GradeEntity> = dao.gradesOnce(gymId)

    suspend fun boardsOnce(gymId: Int): List<GymBoardEntity> = dao.boardsOnce(gymId)

    suspend fun grade(id: Int): GradeEntity? = dao.grade(id)

    suspend fun gradesByIds(ids: Collection<Int>): Map<Int, GradeEntity> {
        val unique = ids.distinct()
        if (unique.isEmpty()) return emptyMap()
        return unique.chunked(500).flatMap { dao.gradesByIds(it) }.associateBy { it.id }
    }

    suspend fun hasCatalog(): Boolean = dao.gymCount() > 0
}
