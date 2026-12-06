package es.chalkin.app.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ChalkinApi {
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("api/auth/me")
    suspend fun me(): UserDto

    @GET("api/gyms?limit=100")
    suspend fun gyms(): List<GymDto>

    @GET("api/gyms/{id}")
    suspend fun gym(@Path("id") id: Int): GymWithGradesDto

    @POST("api/sync")
    suspend fun sync(@Body body: SyncRequestDto): SyncResponseDto

    @GET("api/stats/summary")
    suspend fun statsSummary(): StatsSummaryDto

    @GET("api/stats/me")
    suspend fun stats(): StatsDto

    @GET("api/stats/yearly")
    suspend fun yearlyStats(): YearlyStatsDto

    @GET("api/social/feed")
    suspend fun feed(): FeedResponseDto

    @GET("api/social/users/{id}")
    suspend fun userProfile(@Path("id") id: Int): UserProfileDto

    @GET("api/competitions")
    suspend fun competitions(): List<CompetitionDto>

    @GET("api/stats/friends-leaderboard")
    suspend fun friendsLeaderboard(@Query("period") period: String): FriendsLeaderboardDto

    @GET("api/stats/wrapped")
    suspend fun wrapped(): WrappedDto
}

