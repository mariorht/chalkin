package es.chalkin.app.data.remote

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ChalkinApi {
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @POST("api/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): LoginResponse

    @POST("api/auth/logout")
    suspend fun logout(@Body body: RefreshRequest)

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

    @GET("api/sessions")
    suspend fun sessions(
        @Query("limit") limit: Int = 100,
        @Query("skip") skip: Int = 0,
    ): List<SessionSummaryDto>

    @GET("api/sessions/{id}")
    suspend fun session(@Path("id") id: Int): SessionDetailDto

    @PATCH("api/sessions/{id}")
    suspend fun updateSession(
        @Path("id") id: Int,
        @Body body: SessionPatchDto,
    ): SessionSummaryDto

    @DELETE("api/sessions/{id}")
    suspend fun deleteSession(@Path("id") id: Int)

    @PATCH("api/auth/me")
    suspend fun updateProfile(@Body body: ProfileUpdateDto): UserDto

    @Multipart
    @POST("api/auth/me/picture")
    suspend fun uploadProfilePicture(
        @Part file: MultipartBody.Part,
    ): UserDto

    @DELETE("api/auth/me/picture")
    suspend fun deleteProfilePicture(): UserDto

    @GET("api/stats/friends-leaderboard")
    suspend fun friendsLeaderboard(@Query("period") period: String): FriendsLeaderboardDto

    @GET("api/stats/wrapped")
    suspend fun wrapped(): WrappedDto
}

