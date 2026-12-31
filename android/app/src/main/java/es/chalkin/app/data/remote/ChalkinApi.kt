package es.chalkin.app.data.remote

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ChalkinApi {
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @POST("api/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): LoginResponse

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body body: ForgotPasswordRequest): ForgotPasswordResponse

    @POST("api/auth/logout")
    suspend fun logout(@Body body: RefreshRequest)

    @GET("api/auth/me")
    suspend fun me(): UserDto

    @GET("api/gyms?limit=100")
    suspend fun gyms(): List<GymDto>

    @GET("api/gyms/{id}")
    suspend fun gym(
        @Path("id") id: Int,
        @Query("discipline") discipline: String = "all",
    ): GymWithGradesDto

    @POST("api/gyms")
    suspend fun createGym(@Body body: GymCreateDto): GymDto

    @PATCH("api/gyms/{id}")
    suspend fun updateGym(@Path("id") id: Int, @Body body: GymUpdateDto): GymDto

    @POST("api/gyms/{id}/boards")
    suspend fun createGymBoard(
        @Path("id") gymId: Int,
        @Body body: GymBoardCreateDto,
    ): GymBoardDto

    @DELETE("api/gyms/{id}/boards/{boardId}")
    suspend fun deleteGymBoard(
        @Path("id") gymId: Int,
        @Path("boardId") boardId: Int,
    )

    @POST("api/grades")
    suspend fun createGrade(@Body body: GradeCreateDto): GradeDto

    @PATCH("api/grades/{id}")
    suspend fun updateGrade(@Path("id") id: Int, @Body body: GradeUpdateDto): GradeDto

    @DELETE("api/grades/{id}")
    suspend fun deleteGrade(@Path("id") id: Int)

    @POST("api/grades/{id}/restore")
    suspend fun restoreGrade(@Path("id") id: Int): GradeDto

    @DELETE("api/gyms/{id}")
    suspend fun deleteGym(@Path("id") id: Int)

    @POST("api/sync")
    suspend fun sync(@Body body: SyncRequestDto): SyncResponseDto

    @GET("api/workouts")
    suspend fun workouts(): List<WorkoutDto>

    @GET("api/workouts/{id}")
    suspend fun workout(@Path("id") id: Int): WorkoutDto

    @POST("api/workouts")
    suspend fun createWorkout(@Body body: WorkoutCreateDto): WorkoutDto

    @PATCH("api/workouts/{id}")
    suspend fun updateWorkout(
        @Path("id") id: Int,
        @Body body: WorkoutCreateDto,
    ): WorkoutDto

    @DELETE("api/workouts/{id}")
    suspend fun deleteWorkout(@Path("id") id: Int)

    @POST("api/workouts/{id}/duplicate")
    suspend fun duplicateWorkout(@Path("id") id: Int): WorkoutDto

    @GET("api/stats/me")
    suspend fun stats(): StatsDto

    @GET("api/stats/yearly")
    suspend fun yearlyStats(): YearlyStatsDto

    @GET("api/social/feed")
    suspend fun feed(
        @Query("skip") skip: Int = 0,
        @Query("limit") limit: Int = 20,
    ): FeedResponseDto

    @GET("api/social/friends")
    suspend fun friends(): List<FriendDto>

    @GET("api/social/friends/requests")
    suspend fun friendRequests(): List<FriendshipRequestDto>

    @GET("api/social/search")
    suspend fun searchUsers(@Query("q") query: String): List<UserSearchResultDto>

    @GET("api/social/search/suggestions")
    suspend fun friendSuggestions(
        @Query("skip") skip: Int = 0,
        @Query("limit") limit: Int = 10,
    ): SuggestionsResponseDto

    @POST("api/social/friends")
    suspend fun sendFriendRequest(@Body body: FriendshipCreateDto): FriendshipRequestDto

    @POST("api/social/friends/requests/{id}/accept")
    suspend fun acceptFriendRequest(@Path("id") id: Int): FriendshipRequestDto

    @POST("api/social/friends/requests/{id}/reject")
    suspend fun rejectFriendRequest(@Path("id") id: Int)

    @DELETE("api/social/friends/{id}")
    suspend fun removeFriend(@Path("id") friendId: Int)

    @GET("api/social/users/{id}")
    suspend fun userProfile(@Path("id") id: Int): UserProfileDto

    @GET("api/social/users/{id}/sessions")
    suspend fun userSessions(
        @Path("id") id: Int,
        @Query("skip") skip: Int = 0,
        @Query("limit") limit: Int = 50,
    ): FeedResponseDto

    @GET("api/admin/me")
    suspend fun adminMe(): AdminUserDto

    @GET("api/admin/users")
    suspend fun adminUsers(@Query("q") query: String = ""): List<AdminUserDto>

    @POST("api/admin/users/{id}/password-reset")
    suspend fun generatePasswordReset(@Path("id") id: Int): PasswordResetLinkDto

    @PATCH("api/admin/gyms/{id}/verification")
    suspend fun setGymVerification(
        @Path("id") id: Int,
        @Body body: GymVerificationDto,
    ): GymDto

    @POST("api/invitations/generate")
    suspend fun generateInvitation(): InvitationLinkDto

    @POST("api/competitions")
    suspend fun createCompetition(@Body body: CompetitionCreateDto): CompetitionDto

    @PATCH("api/competitions/{id}")
    suspend fun updateCompetition(
        @Path("id") id: Int,
        @Body body: CompetitionCreateDto,
    ): CompetitionDto

    @PUT("api/competitions/{id}/points")
    suspend fun setCompetitionPoints(
        @Path("id") id: Int,
        @Body points: List<CompetitionPointDto>,
    ): CompetitionDto

    @DELETE("api/competitions/{id}")
    suspend fun deleteCompetition(@Path("id") id: Int)

    @GET("api/competitions")
    suspend fun competitions(): List<CompetitionDto>

    @GET("api/competitions/running")
    suspend fun runningCompetition(@Query("gym_id") gymId: Int): CompetitionDto?

    @GET("api/competitions/{id}")
    suspend fun competition(@Path("id") id: Int): CompetitionDto

    @GET("api/competitions/{id}/leaderboard")
    suspend fun competitionLeaderboard(@Path("id") id: Int): CompetitionLeaderboardDto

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

    @DELETE("api/sessions/exercises/{id}")
    suspend fun deleteExercise(@Path("id") id: Int)

    @PATCH("api/sessions/exercises/{id}")
    suspend fun updateExercise(
        @Path("id") id: Int,
        @Body body: ExercisePatchDto,
    )

    @DELETE("api/ascents/{id}")
    suspend fun deleteAscent(@Path("id") id: Int)

    @PATCH("api/ascents/{id}")
    suspend fun updateAscent(
        @Path("id") id: Int,
        @Body body: AscentPatchDto,
    )

    @POST("api/sessions/{id}/reopen")
    suspend fun reopenSession(@Path("id") id: Int)

    @POST("api/strava/upload-session/{id}")
    suspend fun uploadSessionToStrava(@Path("id") id: Int): StravaUploadDto

    @GET("api/strava/status")
    suspend fun stravaStatus(): StravaStatusDto

    @GET("api/strava/connect")
    suspend fun stravaConnect(): StravaConnectDto

    @DELETE("api/strava/disconnect")
    suspend fun stravaDisconnect()

    @PATCH("api/auth/me")
    suspend fun updateProfile(@Body body: kotlinx.serialization.json.JsonObject): UserDto

    @DELETE("api/auth/me")
    suspend fun deleteAccount(@Body body: DeleteAccountRequest)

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
    suspend fun wrapped(@Query("year") year: Int? = null): WrappedDto

    @GET("api/stats/activity-calendar")
    suspend fun activityCalendar(
        @Query("year") year: Int,
        @Query("month") month: Int,
    ): ActivityCalendarDto

    @GET("api/stats/wrapped/summary")
    suspend fun wrappedSummary(@Query("year") year: Int? = null): WrappedSummaryDto

    @GET("api/achievements/me")
    suspend fun myAchievements(): UserAchievementsDto

    @GET("api/achievements/users/{id}")
    suspend fun userAchievements(@Path("id") id: Int): UserAchievementsDto

    @GET("api/achievements/unseen")
    suspend fun unseenAchievements(): UnseenAchievementsDto

    @POST("api/achievements/mark-seen")
    suspend fun markAchievementsSeen(@Body body: MarkSeenRequestDto = MarkSeenRequestDto())
}

