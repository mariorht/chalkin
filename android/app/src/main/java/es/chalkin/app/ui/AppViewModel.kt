package es.chalkin.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.MarkSeenRequestDto
import es.chalkin.app.data.remote.UnseenAchievementDto
import es.chalkin.app.sync.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AppUiState(
    val loggedIn: Boolean = false,
    val username: String? = null,
    val profilePicture: String? = null,
    val bootstrapping: Boolean = false,
    val unseenUnlocks: List<UnseenAchievementDto> = emptyList(),
)

@HiltViewModel
class AppViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionRepository: SessionRepository,
    private val syncScheduler: SyncScheduler,
    private val api: ChalkinApi,
) : ViewModel() {
    private val _ui = MutableStateFlow(
        AppUiState(
            loggedIn = authRepository.isLoggedIn(),
            username = authRepository.username(),
            profilePicture = authRepository.profilePicture(),
        )
    )
    val ui = _ui.asStateFlow()

    private var lastPendingCount: Int = 0
    private var checkingUnseen: Boolean = false

    init {
        // Sessions created before refresh tokens existed cannot be renewed:
        // force a single sign-in after the migration.
        if (_ui.value.loggedIn && authRepository.refreshToken().isNullOrBlank()) {
            authRepository.logout()
            viewModelScope.launch { sessionRepository.clearAll() }
            _ui.value = AppUiState(loggedIn = false)
        } else if (_ui.value.loggedIn) {
            bootstrap()
        }

        // Whenever an offline session finishes syncing (pending drops to 0),
        // immediately check if the server unlocked any new achievements.
        viewModelScope.launch {
            sessionRepository.pendingCount.collect { count ->
                if (_ui.value.loggedIn && lastPendingCount > 0 && count == 0) {
                    checkUnseenAchievements()
                }
                lastPendingCount = count
            }
        }
    }

    fun onLoggedIn() {
        _ui.value = _ui.value.copy(
            loggedIn = true,
            username = authRepository.username(),
            profilePicture = authRepository.profilePicture(),
        )
        bootstrap()
    }

    fun logout() {
        val refresh = authRepository.refreshToken()
        authRepository.logout()
        _ui.value = AppUiState(loggedIn = false)
        viewModelScope.launch {
            authRepository.revokeSession(refresh)
            sessionRepository.clearAll()
        }
    }

    private fun bootstrap() {
        _ui.value = _ui.value.copy(bootstrapping = true)
        viewModelScope.launch {
            authRepository.refreshProfile()
            if (!authRepository.isLoggedIn()) {
                _ui.value = AppUiState(loggedIn = false)
                return@launch
            }
            syncScheduler.enqueue()
            _ui.value = _ui.value.copy(
                bootstrapping = false,
                username = authRepository.username(),
                profilePicture = authRepository.profilePicture(),
            )
            checkUnseenAchievements()
        }
    }

    fun refreshHeader() {
        if (!_ui.value.loggedIn) return
        viewModelScope.launch {
            authRepository.refreshProfile()
            if (!authRepository.isLoggedIn()) {
                _ui.value = AppUiState(loggedIn = false)
                return@launch
            }
            _ui.value = _ui.value.copy(
                username = authRepository.username(),
                profilePicture = authRepository.profilePicture(),
            )
            checkUnseenAchievements()
        }
    }

    fun checkUnseenAchievements() {
        if (!_ui.value.loggedIn || checkingUnseen || _ui.value.unseenUnlocks.isNotEmpty()) return
        checkingUnseen = true
        viewModelScope.launch {
            try {
                val res = runCatching { api.unseenAchievements() }.getOrNull()
                if (res != null && res.unlocks.isNotEmpty()) {
                    _ui.value = _ui.value.copy(unseenUnlocks = res.unlocks)
                }
            } finally {
                checkingUnseen = false
            }
        }
    }

    fun dismissUnseenAchievements() {
        val ids = _ui.value.unseenUnlocks.map { it.id }
        _ui.value = _ui.value.copy(unseenUnlocks = emptyList())
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching { api.markAchievementsSeen(MarkSeenRequestDto(ids = ids)) }
        }
    }
}
