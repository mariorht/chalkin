package es.chalkin.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class TokenUser(
    val id: Int,
    val username: String,
    val email: String,
    @SerialName("profile_picture") val profilePicture: String? = null,
)

@Serializable
data class LoginResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "bearer",
    @SerialName("expires_in") val expiresIn: Long = 0,
    @SerialName("refresh_token") val refreshToken: String? = null,
    val user: TokenUser? = null,
)

@Serializable
data class RefreshRequest(
    @SerialName("refresh_token") val refreshToken: String? = null,
)

@Serializable
data class UserDto(
    val id: Int,
    val username: String,
    val email: String,
    @SerialName("profile_picture") val profilePicture: String? = null,
    @SerialName("home_gym_id") val homeGymId: Int? = null,
)

@Serializable
data class GymDto(
    val id: Int,
    val name: String,
    val location: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("grading_system_type") val gradingSystemType: String? = null,
    @SerialName("is_verified") val isVerified: Boolean = false,
    @SerialName("has_rope") val hasRope: Boolean = false,
)

@Serializable
data class GymBoardDto(
    val id: Int = 0,
    @SerialName("gym_id") val gymId: Int = 0,
    @SerialName("board_type") val boardType: String,
    @SerialName("grading_system") val gradingSystem: String = "v-scale",
    @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class GymBoardCreateDto(
    @SerialName("board_type") val boardType: String,
)

@Serializable
data class GradeDto(
    val id: Int,
    @SerialName("gym_id") val gymId: Int,
    val label: String,
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("relative_difficulty") val relativeDifficulty: Double,
    val order: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
    val discipline: String = "boulder",
    @SerialName("board_type") val boardType: String? = null,
)

@Serializable
data class GymWithGradesDto(
    val id: Int,
    val name: String,
    val location: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("grading_system_type") val gradingSystemType: String? = null,
    @SerialName("is_verified") val isVerified: Boolean = false,
    @SerialName("has_rope") val hasRope: Boolean = false,
    val grades: List<GradeDto> = emptyList(),
    val boards: List<GymBoardDto> = emptyList(),
)

@Serializable
data class SyncAscentDto(
    @SerialName("client_uuid") val clientUuid: String,
    @SerialName("grade_id") val gradeId: Int,
    val status: String,
    val attempts: Int = 1,
    val notes: String? = null,
    @SerialName("board_type") val boardType: String? = null,
    @SerialName("climb_name") val climbName: String? = null,
    val angle: Int? = null,
    @SerialName("competition_id") val competitionId: Int? = null,
    @SerialName("competition_block") val competitionBlock: Int? = null,
)

@Serializable
data class SyncSenseRepDto(
    @SerialName("client_uuid") val clientUuid: String,
    @SerialName("set_index") val setIndex: Int = 1,
    @SerialName("rep_index") val repIndex: Int = 1,
    @SerialName("peak_force_kg") val peakForceKg: Double? = null,
    @SerialName("mean_force_kg") val meanForceKg: Double? = null,
    @SerialName("rfd_kg_s") val rfdKgS: Double? = null,
    @SerialName("tut_s") val tutS: Double? = null,
    @SerialName("duration_s") val durationS: Double? = null,
    val source: String = "sense",
    @SerialName("measured_at") val measuredAt: String? = null,
)

@Serializable
data class SyncExerciseDto(
    @SerialName("client_uuid") val clientUuid: String,
    @SerialName("exercise_type") val exerciseType: String,
    val sets: Int? = null,
    val reps: String? = null,
    val weight: Double? = null,
    val notes: String? = null,
    val protocol: String? = null,
    @SerialName("edge_depth_mm") val edgeDepthMm: Int? = null,
    val hand: String? = null,
    val grip: String? = null,
    @SerialName("added_weight_kg") val addedWeightKg: Double? = null,
    @SerialName("body_weight_kg") val bodyWeightKg: Double? = null,
    @SerialName("workout_id") val workoutId: Int? = null,
    @SerialName("workout_block_id") val workoutBlockId: Int? = null,
    @SerialName("workout_name") val workoutName: String? = null,
    @SerialName("completed_sets") val completedSets: Int? = null,
    @SerialName("completed_reps") val completedReps: Int? = null,
    @SerialName("actual_work_seconds") val actualWorkSeconds: Int? = null,
    @SerialName("sense_reps") val senseReps: List<SyncSenseRepDto> = emptyList(),
)

@Serializable
data class SyncSessionDto(
    @SerialName("client_uuid") val clientUuid: String,
    @SerialName("session_id") val sessionId: Int? = null,
    @SerialName("gym_id") val gymId: Int?,
    @SerialName("activity_type") val activityType: String,
    val date: String,
    val title: String? = null,
    val subtitle: String? = null,
    val notes: String? = null,
    @SerialName("started_at") val startedAt: String,
    @SerialName("ended_at") val endedAt: String? = null,
    val ascents: List<SyncAscentDto> = emptyList(),
    val exercises: List<SyncExerciseDto> = emptyList(),
)

@Serializable
data class SyncRequestDto(
    val sessions: List<SyncSessionDto>,
)

@Serializable
data class SyncResultDto(
    @SerialName("client_uuid") val clientUuid: String,
    @SerialName("session_id") val sessionId: Int? = null,
    val status: String,
    val error: String? = null,
)

@Serializable
data class SyncResponseDto(
    val results: List<SyncResultDto>,
    @SerialName("synced_at") val syncedAt: String,
)

@Serializable
data class StatsSummaryDto(
    @SerialName("sends_this_week") val sendsThisWeek: Int = 0,
    @SerialName("flashes_this_week") val flashesThisWeek: Int = 0,
    @SerialName("total_sessions") val totalSessions: Int = 0,
    @SerialName("max_grade_label") val maxGradeLabel: String? = null,
    @SerialName("ascents_this_week") val ascentsThisWeek: Int = 0,
    @SerialName("boulder_ascents_this_week") val boulderAscentsThisWeek: Int = 0,
    @SerialName("rope_ascents_this_week") val ropeAscentsThisWeek: Int = 0,
    @SerialName("board_ascents_this_week") val boardAscentsThisWeek: Int = 0,
    @SerialName("max_rope_grade_this_week") val maxRopeGradeThisWeek: String? = null,
    @SerialName("max_board_grade_this_week") val maxBoardGradeThisWeek: String? = null,
)

@Serializable
data class GradeDistributionDto(
    @SerialName("grade_label") val label: String,
    @SerialName("gym_name") val gymName: String? = null,
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("relative_difficulty") val relativeDifficulty: Double = 0.0,
    val count: Int = 0,
    val sends: Int = 0,
    val flashes: Int = 0,
)

@Serializable
data class DisciplineStatsDto(
    @SerialName("total_ascents") val totalAscents: Int = 0,
    @SerialName("unique_ascents") val uniqueAscents: Int = 0,
    val sends: Int = 0,
    val flashes: Int = 0,
    @SerialName("max_grade") val maxGrade: String? = null,
    @SerialName("max_relative_difficulty") val maxRelativeDifficulty: Double? = null,
)

@Serializable
data class BoardTypeStatsDto(
    @SerialName("board_type") val boardType: String = "other",
    @SerialName("total_ascents") val totalAscents: Int = 0,
    @SerialName("unique_ascents") val uniqueAscents: Int = 0,
    val sends: Int = 0,
    val flashes: Int = 0,
    @SerialName("max_grade") val maxGrade: String? = null,
)

@Serializable
data class BoardStatsDto(
    @SerialName("total_ascents") val totalAscents: Int = 0,
    @SerialName("unique_ascents") val uniqueAscents: Int = 0,
    val sends: Int = 0,
    val flashes: Int = 0,
    @SerialName("max_grade") val maxGrade: String? = null,
    @SerialName("by_type") val byType: List<BoardTypeStatsDto> = emptyList(),
)

@Serializable
data class BoardGradeDistributionDto(
    @SerialName("grade_label") val label: String,
    @SerialName("gym_name") val gymName: String? = null,
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("relative_difficulty") val relativeDifficulty: Double = 0.0,
    @SerialName("board_type") val boardType: String? = null,
    val count: Int = 0,
    val sends: Int = 0,
    val flashes: Int = 0,
)

@Serializable
data class StatsDto(
    @SerialName("total_sessions") val totalSessions: Int = 0,
    @SerialName("total_ascents") val totalAscents: Int = 0,
    @SerialName("unique_ascents") val uniqueAscents: Int = 0,
    @SerialName("total_sends") val totalSends: Int = 0,
    @SerialName("total_flashes") val totalFlashes: Int = 0,
    @SerialName("max_grade_ever") val maxGradeEver: String? = null,
    @SerialName("max_grade_ever_gym") val maxGradeEverGym: String? = null,
    @SerialName("current_max_grade") val currentMaxGrade: String? = null,
    @SerialName("current_max_grade_gym") val currentMaxGradeGym: String? = null,
    @SerialName("sends_this_week") val sendsThisWeek: Int = 0,
    @SerialName("flashes_this_week") val flashesThisWeek: Int = 0,
    @SerialName("max_grade_label") val maxGradeLabel: String? = null,
    @SerialName("grade_distribution") val gradeDistribution: List<GradeDistributionDto> = emptyList(),
    @SerialName("gym_breakdown") val gymBreakdown: List<GymBreakdownDto> = emptyList(),
    @SerialName("rope_stats") val ropeStats: DisciplineStatsDto = DisciplineStatsDto(),
    @SerialName("board_stats") val boardStats: BoardStatsDto = BoardStatsDto(),
    @SerialName("rope_grade_distribution") val ropeGradeDistribution: List<GradeDistributionDto> = emptyList(),
    @SerialName("board_grade_distribution") val boardGradeDistribution: List<BoardGradeDistributionDto> = emptyList(),
)

@Serializable
data class GymBreakdownDto(
    @SerialName("gym_id") val gymId: Int = 0,
    @SerialName("gym_name") val gymName: String = "",
    @SerialName("total_sessions") val totalSessions: Int = 0,
    @SerialName("total_ascents") val totalAscents: Int = 0,
    @SerialName("favorite_grade") val favoriteGrade: String? = null,
)

@Serializable
data class YearlyStatsDto(
    @SerialName("total_sessions") val totalSessions: Int = 0,
    @SerialName("total_ascents") val totalAscents: Int = 0,
    @SerialName("total_sends") val totalSends: Int = 0,
    @SerialName("total_flashes") val totalFlashes: Int = 0,
    @SerialName("max_grade") val maxGrade: String? = null,
    @SerialName("monthly_stats") val monthlyStats: List<MonthlyStatDto> = emptyList(),
)

@Serializable
data class MonthlyStatDto(
    val month: String = "",
    val sessions: Int = 0,
    val ascents: Int = 0,
    @SerialName("unique_ascents") val uniqueAscents: Int = 0,
    val sends: Int = 0,
    val flashes: Int = 0,
)

@Serializable
data class FeedItemDto(
    @SerialName("session_id") val sessionId: Int,
    @SerialName("user_id") val userId: Int,
    val username: String,
    @SerialName("profile_picture") val profilePicture: String? = null,
    @SerialName("activity_type") val activityType: String? = null,
    @SerialName("gym_name") val gymName: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val date: String,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("total_ascents") val totalAscents: Int = 0,
    val flashes: Int = 0,
    val sends: Int = 0,
    @SerialName("max_grade_label") val maxGradeLabel: String? = null,
    @SerialName("boulder_ascents") val boulderAscents: Int = 0,
    @SerialName("rope_ascents") val ropeAscents: Int = 0,
    @SerialName("board_ascents") val boardAscents: Int = 0,
    @SerialName("max_boulder_grade") val maxBoulderGrade: String? = null,
    @SerialName("max_rope_grade") val maxRopeGrade: String? = null,
    @SerialName("max_board_grade") val maxBoardGrade: String? = null,
    @SerialName("is_own") val isOwn: Boolean = false,
)

@Serializable
data class FeedResponseDto(
    val items: List<FeedItemDto> = emptyList(),
    @SerialName("has_more") val hasMore: Boolean = false,
)

@Serializable
data class UserProfileDto(
    val id: Int,
    val username: String,
    @SerialName("profile_picture") val profilePicture: String? = null,
    @SerialName("home_gym_id") val homeGymId: Int? = null,
    @SerialName("home_gym_name") val homeGymName: String? = null,
    @SerialName("friendship_status") val friendshipStatus: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("total_sessions") val totalSessions: Int = 0,
    @SerialName("total_sends") val totalSends: Int = 0,
    @SerialName("max_grade_label") val maxGradeLabel: String? = null,
    @SerialName("recent_sessions") val recentSessions: List<FeedItemDto> = emptyList(),
)

@Serializable
data class CompetitionDto(
    val id: Int,
    val name: String,
    @SerialName("gym_id") val gymId: Int = 0,
    @SerialName("gym_name") val gymName: String? = null,
    val description: String? = null,
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
    val status: String = "active",
    @SerialName("is_running") val isRunning: Boolean = false,
    @SerialName("total_weeks") val totalWeeks: Int = 0,
    @SerialName("week_offsets") val weekOffsets: List<Int> = emptyList(),
    val points: List<CompetitionPointResponseDto> = emptyList(),
)

@Serializable
data class CompetitionPointResponseDto(
    @SerialName("grade_id") val gradeId: Int = 0,
    val points: Int = 0,
    @SerialName("label") val label: String? = null,
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("relative_difficulty") val relativeDifficulty: Double? = null,
)

@Serializable
data class FriendsLeaderboardDto(
    val gyms: List<FriendsGymDto> = emptyList(),
)

@Serializable
data class FriendsGymDto(
    @SerialName("gym_id") val gymId: Int,
    @SerialName("gym_name") val gymName: String,
    val grades: List<FriendsGradeDto> = emptyList(),
    @SerialName("user_totals") val userTotals: List<FriendsUserTotalDto> = emptyList(),
)

@Serializable
data class FriendsGradeDto(
    @SerialName("grade_id") val gradeId: Int,
    val label: String,
    val color: String? = null,
    val difficulty: Double = 0.0,
    val users: List<FriendsGradeUserDto> = emptyList(),
)

@Serializable
data class FriendsGradeUserDto(
    @SerialName("user_id") val userId: Int,
    val username: String,
    @SerialName("is_current_user") val isCurrentUser: Boolean = false,
    val sends: Int = 0,
)

@Serializable
data class FriendsUserTotalDto(
    @SerialName("user_id") val userId: Int,
    val username: String,
    @SerialName("is_current_user") val isCurrentUser: Boolean = false,
    @SerialName("total_sends") val totalSends: Int = 0,
    val rank: Int = 0,
)

@Serializable
data class WrappedDto(
    val year: Int,
    val available: Boolean = false,
    val user: WrappedUserDto? = null,
    val totals: WrappedTotalsDto = WrappedTotalsDto(),
    val status: WrappedStatusDto = WrappedStatusDto(),
    @SerialName("top_gym") val topGym: WrappedGymDto? = null,
    val gyms: List<WrappedGymDto> = emptyList(),
    @SerialName("top_grade") val topGrade: WrappedGradeDto? = null,
    @SerialName("grade_distribution") val gradeDistribution: List<WrappedGradeDto> = emptyList(),
    @SerialName("hardest_grade") val hardestGrade: WrappedGradeDto? = null,
    @SerialName("first_grade") val firstGrade: WrappedGradeDto? = null,
    val progression: List<WrappedGradeDto> = emptyList(),
    val months: List<WrappedMonthDto> = emptyList(),
    @SerialName("best_month") val bestMonth: WrappedMonthDto? = null,
    @SerialName("best_day") val bestDay: WrappedDayDto? = null,
    @SerialName("active_weeks") val activeWeeks: List<Int> = emptyList(),
    @SerialName("iso_weeks") val isoWeeks: Int = 52,
    val tribe: WrappedTribeDto? = null,
    val league: WrappedLeagueDto? = null,
)

@Serializable data class WrappedTribeDto(
    val entries: List<WrappedTribeEntryDto> = emptyList(),
    val rank: Int = 0,
    val total: Int = 0,
)

@Serializable data class WrappedTribeEntryDto(
    @SerialName("user_id") val userId: Int = 0,
    val username: String = "",
    @SerialName("profile_picture") val profilePicture: String? = null,
    val sessions: Int = 0,
    val blocks: Int = 0,
    @SerialName("is_me") val isMe: Boolean = false,
    val rank: Int = 0,
)

@Serializable data class WrappedLeagueDto(
    @SerialName("competition_id") val competitionId: Int = 0,
    val name: String = "",
    @SerialName("gym_name") val gymName: String? = null,
    val rank: Int = 0,
    @SerialName("total_participants") val totalParticipants: Int = 0,
    val points: Int = 0,
    @SerialName("scored_boulders") val scoredBoulders: Int = 0,
    @SerialName("best_week") val bestWeek: Int? = null,
    @SerialName("best_week_points") val bestWeekPoints: Int = 0,
    val podium: List<WrappedLeagueEntryDto> = emptyList(),
)

@Serializable data class WrappedLeagueEntryDto(
    @SerialName("user_id") val userId: Int = 0,
    val username: String = "",
    @SerialName("profile_picture") val profilePicture: String? = null,
    val points: Int = 0,
    @SerialName("scored_boulders") val scoredBoulders: Int = 0,
    @SerialName("is_me") val isMe: Boolean = false,
)

@Serializable data class WrappedUserDto(val username: String = "", @SerialName("profile_picture") val profilePicture: String? = null)
@Serializable data class WrappedTotalsDto(
    val sessions: Int = 0, val blocks: Int = 0, val ascents: Int = 0,
    val hours: Int = 0, val gyms: Int = 0,
    @SerialName("days_active") val daysActive: Int = 0,
    @SerialName("weeks_active") val weeksActive: Int = 0,
    @SerialName("longest_streak") val longestStreak: Int = 0,
)
@Serializable data class WrappedStatusDto(
    val flash: Int = 0, val send: Int = 0, val repeat: Int = 0,
    val project: Int = 0, val attempt: Int = 0,
    val blocks: Int = 0, @SerialName("flash_pct") val flashPct: Int = 0,
)
@Serializable data class WrappedGymDto(
    @SerialName("gym_id") val gymId: Int = 0, val name: String = "",
    val sessions: Int = 0, @SerialName("share_pct") val sharePct: Int = 0,
)
@Serializable data class WrappedGradeDto(
    @SerialName("grade_id") val gradeId: Int = 0, val label: String = "",
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("relative_difficulty") val relativeDifficulty: Double = 0.0,
    val count: Int = 0, val sends: Int = 0, val flashes: Int = 0,
    @SerialName("first_date") val firstDate: String? = null,
)
@Serializable data class WrappedMonthDto(
    val month: Int = 0, val name: String = "", val short: String = "",
    val sessions: Int = 0, val blocks: Int = 0, val ascents: Int = 0,
)
@Serializable data class WrappedDayDto(val date: String = "", val blocks: Int = 0)

@Serializable
data class SessionSummaryDto(
    val id: Int,
    @SerialName("user_id") val userId: Int = 0,
    @SerialName("gym_id") val gymId: Int? = null,
    @SerialName("activity_type") val activityType: String = "gym",
    val date: String,
    val title: String? = null,
    val subtitle: String? = null,
    val notes: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("gym_name") val gymName: String? = null,
    @SerialName("total_ascents") val totalAscents: Int = 0,
    val flashes: Int = 0,
    val sends: Int = 0,
    @SerialName("max_grade_label") val maxGradeLabel: String? = null,
    @SerialName("boulder_ascents") val boulderAscents: Int = 0,
    @SerialName("rope_ascents") val ropeAscents: Int = 0,
    @SerialName("board_ascents") val boardAscents: Int = 0,
    @SerialName("max_boulder_grade") val maxBoulderGrade: String? = null,
    @SerialName("max_rope_grade") val maxRopeGrade: String? = null,
    @SerialName("max_board_grade") val maxBoardGrade: String? = null,
)

@Serializable
data class SessionDetailDto(
    val id: Int,
    @SerialName("user_id") val userId: Int = 0,
    @SerialName("gym_id") val gymId: Int? = null,
    @SerialName("activity_type") val activityType: String = "gym",
    val date: String,
    val title: String? = null,
    val subtitle: String? = null,
    val notes: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("gym_name") val gymName: String? = null,
    val ascents: List<AscentDetailDto> = emptyList(),
    val exercises: List<ExerciseDetailDto> = emptyList(),
    @SerialName("total_ascents") val totalAscents: Int = 0,
    val flashes: Int = 0,
    val sends: Int = 0,
    @SerialName("max_grade_label") val maxGradeLabel: String? = null,
    @SerialName("boulder_ascents") val boulderAscents: Int = 0,
    @SerialName("rope_ascents") val ropeAscents: Int = 0,
    @SerialName("board_ascents") val boardAscents: Int = 0,
    @SerialName("max_boulder_grade") val maxBoulderGrade: String? = null,
    @SerialName("max_rope_grade") val maxRopeGrade: String? = null,
    @SerialName("max_board_grade") val maxBoardGrade: String? = null,
)

@Serializable
data class ExerciseDetailDto(
    val id: Int,
    @SerialName("client_uuid") val clientUuid: String? = null,
    @SerialName("exercise_type") val exerciseType: String = "",
    val sets: Int? = null,
    val reps: String? = null,
    val weight: Double? = null,
    val notes: String? = null,
    val protocol: String? = null,
    @SerialName("edge_depth_mm") val edgeDepthMm: Int? = null,
    val hand: String? = null,
    val grip: String? = null,
    @SerialName("added_weight_kg") val addedWeightKg: Double? = null,
    @SerialName("body_weight_kg") val bodyWeightKg: Double? = null,
    @SerialName("workout_id") val workoutId: Int? = null,
    @SerialName("workout_block_id") val workoutBlockId: Int? = null,
    @SerialName("workout_name") val workoutName: String? = null,
    @SerialName("completed_sets") val completedSets: Int? = null,
    @SerialName("completed_reps") val completedReps: Int? = null,
    @SerialName("actual_work_seconds") val actualWorkSeconds: Int? = null,
    @SerialName("sense_reps") val senseReps: List<SenseRepDetailDto> = emptyList(),
)

@Serializable
data class SenseRepDetailDto(
    @SerialName("set_index") val setIndex: Int = 1,
    @SerialName("rep_index") val repIndex: Int = 1,
    @SerialName("peak_force_kg") val peakForceKg: Double? = null,
    @SerialName("mean_force_kg") val meanForceKg: Double? = null,
    @SerialName("rfd_kg_s") val rfdKgS: Double? = null,
    @SerialName("tut_s") val tutS: Double? = null,
    @SerialName("duration_s") val durationS: Double? = null,
    @SerialName("measured_at") val measuredAt: String = "",
)

@Serializable
data class AscentDetailDto(
    val id: Int,
    @SerialName("grade_id") val gradeId: Int,
    val status: String = "send",
    val attempts: Int = 1,
    val notes: String? = null,
    @SerialName("client_uuid") val clientUuid: String? = null,
    @SerialName("board_type") val boardType: String? = null,
    @SerialName("climb_name") val climbName: String? = null,
    val angle: Int? = null,
    @SerialName("competition_id") val competitionId: Int? = null,
    @SerialName("competition_block") val competitionBlock: Int? = null,
)

@Serializable
data class SessionPatchDto(
    val title: String? = null,
    val subtitle: String? = null,
    val notes: String? = null,
)

@Serializable
data class ProfileUpdateDto(
    val username: String? = null,
    val email: String? = null,
    @SerialName("home_gym_id") val homeGymId: Int? = null,
    val password: String? = null,
    @SerialName("current_password") val currentPassword: String? = null,
)

@Serializable
data class FriendDto(
    val id: Int,
    val username: String,
    @SerialName("profile_picture") val profilePicture: String? = null,
    @SerialName("friendship_id") val friendshipId: Int = 0,
    val since: String? = null,
)

@Serializable
data class FriendshipRequestDto(
    val id: Int,
    @SerialName("user_id") val userId: Int = 0,
    @SerialName("friend_id") val friendId: Int = 0,
    val status: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("user_username") val userUsername: String? = null,
    @SerialName("user_profile_picture") val userProfilePicture: String? = null,
    @SerialName("friend_username") val friendUsername: String? = null,
)

@Serializable
data class UserSearchResultDto(
    val id: Int,
    val username: String,
    @SerialName("profile_picture") val profilePicture: String? = null,
    @SerialName("friendship_status") val friendshipStatus: String? = null,
)

@Serializable
data class FriendshipCreateDto(
    @SerialName("friend_id") val friendId: Int,
)

@Serializable
data class WrappedSummaryDto(
    val year: Int = 0,
    val available: Boolean = false,
    val sessions: Int = 0,
    val blocks: Int = 0,
    val hours: Int = 0,
    val gyms: Int = 0,
    @SerialName("max_grade") val maxGrade: String? = null,
)

@Serializable
data class GymCreateDto(
    val name: String,
    val location: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("grading_system_type") val gradingSystemType: String = "colors",
    @SerialName("has_rope") val hasRope: Boolean = false,
)

@Serializable
data class GymUpdateDto(
    val name: String,
    val location: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("grading_system_type") val gradingSystemType: String = "colors",
    @SerialName("has_rope") val hasRope: Boolean = false,
)

@Serializable
data class GradeCreateDto(
    @SerialName("gym_id") val gymId: Int,
    val label: String,
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("relative_difficulty") val relativeDifficulty: Double = 0.0,
    val order: Int = 0,
    val discipline: String = "boulder",
    @SerialName("board_type") val boardType: String? = null,
)

@Serializable
data class GradeUpdateDto(
    val label: String,
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("relative_difficulty") val relativeDifficulty: Double = 0.0,
    val order: Int = 0,
    val discipline: String = "boulder",
    @SerialName("board_type") val boardType: String? = null,
)

@Serializable
data class WorkoutBlockDto(
    val id: Int = 0,
    val position: Int = 0,
    val name: String,
    @SerialName("exercise_type") val exerciseType: String = "fingerboard",
    val notes: String? = null,
    @SerialName("edge_depth_mm") val edgeDepthMm: Int? = null,
    val hand: String? = null,
    val grip: String? = null,
    @SerialName("added_weight_kg") val addedWeightKg: Double? = null,
    @SerialName("body_weight_kg") val bodyWeightKg: Double? = null,
    val sets: Int = 1,
    val reps: Int = 1,
    @SerialName("work_seconds") val workSeconds: Int = 10,
    @SerialName("rest_seconds") val restSeconds: Int = 20,
    @SerialName("set_rest_seconds") val setRestSeconds: Int = 0,
    @SerialName("rest_after_seconds") val restAfterSeconds: Int = 0,
    @SerialName("media_url") val mediaUrl: String? = null,
)

@Serializable
data class WorkoutDto(
    val id: Int,
    val name: String,
    val description: String? = null,
    @SerialName("prep_seconds") val prepSeconds: Int = 10,
    @SerialName("is_system") val isSystem: Boolean = false,
    @SerialName("is_archived") val isArchived: Boolean = false,
    @SerialName("source_workout_id") val sourceWorkoutId: Int? = null,
    @SerialName("total_seconds") val totalSeconds: Int = 0,
    val blocks: List<WorkoutBlockDto> = emptyList(),
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class WorkoutBlockCreateDto(
    val id: Int? = null,
    val name: String,
    @SerialName("exercise_type") val exerciseType: String = "fingerboard",
    val notes: String? = null,
    @SerialName("edge_depth_mm") val edgeDepthMm: Int? = null,
    val hand: String? = null,
    val grip: String? = null,
    @SerialName("added_weight_kg") val addedWeightKg: Double? = null,
    @SerialName("body_weight_kg") val bodyWeightKg: Double? = null,
    val sets: Int = 1,
    val reps: Int = 1,
    @SerialName("work_seconds") val workSeconds: Int = 10,
    @SerialName("rest_seconds") val restSeconds: Int = 20,
    @SerialName("set_rest_seconds") val setRestSeconds: Int = 0,
    @SerialName("rest_after_seconds") val restAfterSeconds: Int = 0,
    @SerialName("media_url") val mediaUrl: String? = null,
)

@Serializable
data class WorkoutCreateDto(
    val name: String,
    val description: String? = null,
    @SerialName("prep_seconds") val prepSeconds: Int = 10,
    val blocks: List<WorkoutBlockCreateDto> = emptyList(),
)

@Serializable
data class CompetitionLeaderboardDto(
    @SerialName("competition_id") val competitionId: Int = 0,
    @SerialName("competition_name") val competitionName: String = "",
    @SerialName("gym_name") val gymName: String? = null,
    val status: String = "",
    val weeks: List<CompetitionWeekDto> = emptyList(),
    val weekly: List<List<LeaderboardEntryDto>> = emptyList(),
    val total: List<LeaderboardEntryDto> = emptyList(),
)

@Serializable
data class CompetitionWeekDto(
    val week: Int = 0,
    @SerialName("start_date") val startDate: String = "",
    @SerialName("end_date") val endDate: String = "",
    @SerialName("is_current") val isCurrent: Boolean = false,
    @SerialName("is_rest") val isRest: Boolean = false,
)

@Serializable
data class LeaderboardEntryDto(
    @SerialName("user_id") val userId: Int = 0,
    val username: String = "",
    @SerialName("profile_picture") val profilePicture: String? = null,
    val points: Int = 0,
    @SerialName("scored_boulders") val scoredBoulders: Int = 0,
    @SerialName("is_me") val isMe: Boolean = false,
    val breakdown: List<GradeBreakdownDto> = emptyList(),
)

@Serializable
data class GradeBreakdownDto(
    @SerialName("grade_id") val gradeId: Int = 0,
    val label: String? = null,
    @SerialName("color_hex") val colorHex: String? = null,
    val count: Int = 0,
    val points: Int = 0,
    val blocks: List<Int> = emptyList(),
)

@Serializable
data class StravaUploadDto(
    // Strava activity ids are 64-bit and can exceed Int (e.g. 21273537716).
    @SerialName("strava_activity_id") val stravaActivityId: Long? = null,
    @SerialName("strava_url") val stravaUrl: String? = null,
    val detail: String? = null,
)

@Serializable
data class DeleteAccountRequest(
    val password: String,
    val confirmation: String,
)

@Serializable
data class SuggestionsResponseDto(
    val users: List<UserSearchResultDto> = emptyList(),
    @SerialName("has_more") val hasMore: Boolean = false,
)

@Serializable
data class AdminUserDto(
    val id: Int,
    val username: String,
    val email: String,
    @SerialName("is_admin") val isAdmin: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class PasswordResetLinkDto(
    @SerialName("reset_path") val resetPath: String = "",
    val token: String = "",
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("email_subject") val emailSubject: String = "",
    @SerialName("email_body") val emailBody: String = "",
)

@Serializable
data class InvitationLinkDto(
    val token: String = "",
    @SerialName("expires_at") val expiresAt: String = "",
    val link: String = "",
)

@Serializable
data class GymVerificationDto(
    @SerialName("is_verified") val isVerified: Boolean,
)

@Serializable
data class CompetitionPointDto(
    @SerialName("grade_id") val gradeId: Int,
    val points: Int = 0,
)

@Serializable
data class CompetitionCreateDto(
    val name: String,
    val description: String? = null,
    @SerialName("gym_id") val gymId: Int,
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
    val status: String = "active",
    @SerialName("week_offsets") val weekOffsets: List<Int> = emptyList(),
    val points: List<CompetitionPointDto> = emptyList(),
)

@Serializable
data class AscentPatchDto(
    val status: String? = null,
    val attempts: Int? = null,
    val notes: String? = null,
)

@Serializable
data class StravaStatusDto(
    val connected: Boolean = false,
    @SerialName("athlete_id") val athleteId: Long? = null,
    @SerialName("is_expired") val isExpired: Boolean = false,
)

@Serializable
data class StravaConnectDto(
    @SerialName("auth_url") val authUrl: String = "",
)

@Serializable
data class ExercisePatchDto(
    @SerialName("exercise_type") val exerciseType: String,
    val sets: Int? = null,
    val reps: String? = null,
    val weight: Double? = null,
    val notes: String? = null,
    val protocol: String? = null,
    @SerialName("edge_depth_mm") val edgeDepthMm: Int? = null,
    val hand: String? = null,
    val grip: String? = null,
    @SerialName("added_weight_kg") val addedWeightKg: Double? = null,
    @SerialName("body_weight_kg") val bodyWeightKg: Double? = null,
)

@Serializable
data class ActivityCalendarDto(
    @SerialName("activity_days") val activityDays: Map<String, Int> = emptyMap(),
    @SerialName("consecutive_weeks") val consecutiveWeeks: Int = 0,
    val year: Int = 0,
    val month: Int = 0,
)

@Serializable
data class AchievementTierDto(
    val tier: Int,
    val threshold: Int,
    val pill: String = "",
    val unlocked: Boolean = false,
    @SerialName("unlocked_at") val unlockedAt: String? = null,
)

@Serializable
data class AchievementItemDto(
    val key: String,
    val category: String,
    val title: String,
    val description: String,
    val icon: String,
    val kind: String,
    val color: String,
    @SerialName("unlocked_tier") val unlockedTier: Int = 0,
    @SerialName("max_tier") val maxTier: Int = 1,
    @SerialName("display_tier") val displayTier: String = "locked",
    val pill: String = "",
    @SerialName("unlocked_at") val unlockedAt: String? = null,
    @SerialName("first_unlocked_at") val firstUnlockedAt: String? = null,
    @SerialName("current_value") val currentValue: Int = 0,
    @SerialName("next_threshold") val nextThreshold: Int? = null,
    @SerialName("progress_ratio") val progressRatio: Double = 0.0,
    @SerialName("progress_text") val progressText: String = "",
    val tiers: List<AchievementTierDto> = emptyList(),
)

@Serializable
data class AchievementCategoryDto(
    val id: String,
    val name: String,
    val color: String,
    @SerialName("unlocked_count") val unlockedCount: Int = 0,
    @SerialName("total_count") val totalCount: Int = 0,
)

@Serializable
data class UserAchievementsDto(
    @SerialName("user_id") val userId: Int,
    val username: String,
    @SerialName("unlocked_count") val unlockedCount: Int = 0,
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("unlocked_tiers_count") val unlockedTiersCount: Int = 0,
    @SerialName("total_tiers_count") val totalTiersCount: Int = 0,
    val categories: List<AchievementCategoryDto> = emptyList(),
    val achievements: List<AchievementItemDto> = emptyList(),
    @SerialName("recent_unlocks") val recentUnlocks: List<AchievementItemDto> = emptyList(),
)

@Serializable
data class UnseenAchievementDto(
    val id: Int,
    val key: String,
    val category: String,
    @SerialName("category_name") val categoryName: String,
    val title: String,
    val description: String,
    val icon: String,
    val kind: String,
    val color: String,
    val tier: Int,
    @SerialName("max_tier") val maxTier: Int,
    @SerialName("display_tier") val displayTier: String,
    val pill: String = "",
    @SerialName("unlocked_at") val unlockedAt: String,
)

@Serializable
data class UnseenAchievementsDto(
    val unlocks: List<UnseenAchievementDto> = emptyList(),
)

@Serializable
data class MarkSeenRequestDto(
    val ids: List<Int>? = null,
)
