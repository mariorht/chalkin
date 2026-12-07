package es.chalkin.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.SessionRepository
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
)

@HiltViewModel
class AppViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionRepository: SessionRepository,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {
    private val _ui = MutableStateFlow(
        AppUiState(
            loggedIn = authRepository.isLoggedIn(),
            username = authRepository.username(),
            profilePicture = authRepository.profilePicture(),
        )
    )
    val ui = _ui.asStateFlow()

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
        }
    }
}
