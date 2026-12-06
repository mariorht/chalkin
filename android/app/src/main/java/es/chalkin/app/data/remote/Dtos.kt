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
    val user: TokenUser? = null,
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
    @SerialName("grading_system_type") val gradingSystemType: String? = null,
    @SerialName("is_verified") val isVerified: Boolean = false,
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
)

@Serializable
data class GymWithGradesDto(
    val id: Int,
    val name: String,
    val location: String? = null,
    @SerialName("grading_system_type") val gradingSystemType: String? = null,
    @SerialName("is_verified") val isVerified: Boolean = false,
    val grades: List<GradeDto> = emptyList(),
)

@Serializable
data class SyncAscentDto(
    @SerialName("client_uuid") val clientUuid: String,
    @SerialName("grade_id") val gradeId: Int,
    val status: String,
    val attempts: Int = 1,
    val notes: String? = null,
    @SerialName("competition_id") val competitionId: Int? = null,
    @SerialName("competition_block") val competitionBlock: Int? = null,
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
)

@Serializable
data class GradeDistributionDto(
    @SerialName("grade_label") val label: String,
    @SerialName("color_hex") val colorHex: String? = null,
    @SerialName("relative_difficulty") val relativeDifficulty: Double = 0.0,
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
)

@Serializable
data class YearlyStatsDto(
    @SerialName("total_sessions") val totalSessions: Int = 0,
    @SerialName("total_sends") val totalSends: Int = 0,
    @SerialName("total_flashes") val totalFlashes: Int = 0,
    @SerialName("max_grade") val maxGrade: String? = null,
)

@Serializable
data class FeedItemDto(
    @SerialName("session_id") val sessionId: Int,
    @SerialName("user_id") val userId: Int,
    val username: String,
    @SerialName("profile_picture") val profilePicture: String? = null,
    @SerialName("activity_type") val activityType: String? = null,
    @SerialName("gym_name") val gymName: String? = null,
    val date: String,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("total_ascents") val totalAscents: Int = 0,
    val flashes: Int = 0,
    val sends: Int = 0,
    @SerialName("max_grade_label") val maxGradeLabel: String? = null,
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
    @SerialName("home_gym_name") val homeGymName: String? = null,
    @SerialName("total_sessions") val totalSessions: Int = 0,
    @SerialName("total_sends") val totalSends: Int = 0,
    @SerialName("max_grade_label") val maxGradeLabel: String? = null,
    @SerialName("recent_sessions") val recentSessions: List<FeedItemDto> = emptyList(),
)

@Serializable
data class CompetitionDto(
    val id: Int,
    val name: String,
    @SerialName("gym_name") val gymName: String? = null,
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
    val status: String = "active",
    @SerialName("is_running") val isRunning: Boolean = false,
    @SerialName("total_weeks") val totalWeeks: Int = 0,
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
    val top_gym: WrappedGymDto? = null,
    val gyms: List<WrappedGymDto> = emptyList(),
    val top_grade: WrappedGradeDto? = null,
    @SerialName("grade_distribution") val gradeDistribution: List<WrappedGradeDto> = emptyList(),
    val hardest_grade: WrappedGradeDto? = null,
    val first_grade: WrappedGradeDto? = null,
    val months: List<WrappedMonthDto> = emptyList(),
    val best_month: WrappedMonthDto? = null,
    val best_day: WrappedDayDto? = null,
    @SerialName("active_weeks") val activeWeeks: List<Int> = emptyList(),
    @SerialName("iso_weeks") val isoWeeks: Int = 52,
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
