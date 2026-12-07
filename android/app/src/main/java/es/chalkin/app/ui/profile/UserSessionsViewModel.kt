package es.chalkin.app.ui.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.FeedItemDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UserSessionsUiState(
    val loading: Boolean = true,
    val username: String = "",
    val items: List<FeedItemDto> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class UserSessionsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val api: ChalkinApi,
) : ViewModel() {
    private val userId: Int = savedStateHandle.get<Int>("userId") ?: 0
    private val _ui = MutableStateFlow(UserSessionsUiState())
    val ui = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching {
                val profile = api.userProfile(userId)
                val sessions = api.userSessions(userId)
                profile to sessions
            }.onSuccess { (profile, sessions) ->
                _ui.value = UserSessionsUiState(
                    loading = false,
                    username = profile.username,
                    items = sessions.items,
                )
            }.onFailure {
                _ui.value = UserSessionsUiState(
                    loading = false,
                    error = "No se pudieron cargar las sesiones.",
                )
            }
        }
    }
}
