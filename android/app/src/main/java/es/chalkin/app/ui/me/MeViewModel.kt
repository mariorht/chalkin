package es.chalkin.app.ui.me

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.SyncRepository
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.UserAchievementsDto
import es.chalkin.app.data.remote.UserProfileDto
import es.chalkin.app.sync.SyncScheduler
import java.time.Year
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MeUiState(
    val loading: Boolean = true,
    val profile: UserProfileDto? = null,
    val achievements: UserAchievementsDto? = null,
    val localSessions: Int = 0,
    val localBlocks: Int = 0,
    val isAdmin: Boolean = false,
    val invitationLink: String? = null,
    val invitationBusy: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class MeViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val api: ChalkinApi,
    private val sessions: SessionRepository,
    private val syncRepository: SyncRepository,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {
    val username: String? = auth.username()
    val email: String? = auth.email()
    val profilePicture: String? = auth.profilePicture()

    private val _ui = MutableStateFlow(MeUiState())
    val ui = _ui.asStateFlow()

    val pending: StateFlow<Int> = sessions.pendingCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val local = sessions.statsForYear(Year.now().value)
            _ui.value = _ui.value.copy(
                localSessions = local.sessions,
                localBlocks = local.blocks,
            )
            val userId = auth.userId()
            if (userId == null) {
                _ui.value = _ui.value.copy(loading = false)
                return@launch
            }
            try {
                val profile = api.userProfile(userId)
                val achievements = runCatching { api.myAchievements() }.getOrNull()
                val isAdmin = runCatching { api.adminMe() }.isSuccess
                _ui.value = _ui.value.copy(
                    loading = false,
                    profile = profile,
                    achievements = achievements,
                    isAdmin = isAdmin,
                    error = null,
                )
            } catch (error: Exception) {
                _ui.value = _ui.value.copy(
                    loading = false,
                    error = "Sin conexión: mostrando datos locales.",
                )
            }
        }
    }

    fun openSession(serverId: Int, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            var localId = sessions.localIdForServerId(serverId)
            if (localId == null) {
                runCatching { syncRepository.pullSessions() }
                localId = sessions.localIdForServerId(serverId)
            }
            localId?.let(onReady)
        }
    }

    fun syncNow() {
        syncScheduler.enqueueNow()
    }

    fun generateInvitation() {
        _ui.value = _ui.value.copy(invitationBusy = true)
        viewModelScope.launch {
            runCatching { api.generateInvitation() }
                .onSuccess {
                    val base = es.chalkin.app.BuildConfig.API_BASE_URL.trimEnd('/')
                    _ui.value = _ui.value.copy(
                        invitationBusy = false,
                        invitationLink = base + it.link,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        invitationBusy = false,
                        error = "No se pudo generar la invitación.",
                    )
                }
        }
    }

    fun clearInvitation() {
        _ui.value = _ui.value.copy(invitationLink = null)
    }
}
