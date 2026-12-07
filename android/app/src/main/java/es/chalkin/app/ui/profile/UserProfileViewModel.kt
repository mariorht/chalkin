package es.chalkin.app.ui.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.FriendshipCreateDto
import es.chalkin.app.data.remote.UserProfileDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UserProfileUiState(
    val loading: Boolean = true,
    val profile: UserProfileDto? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class UserProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val api: ChalkinApi,
) : ViewModel() {
    private val userId: Int = savedStateHandle.get<Int>("userId") ?: 0
    private val _ui = MutableStateFlow(UserProfileUiState())
    val ui = _ui.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(loading = true, error = null)
            runCatching { api.userProfile(userId) }
                .onSuccess { profile ->
                    _ui.value = _ui.value.copy(loading = false, profile = profile)
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loading = false,
                        error = "No se pudo cargar el perfil.",
                    )
                }
        }
    }

    fun addFriend() {
        val profile = _ui.value.profile ?: return
        _ui.value = _ui.value.copy(busy = true)
        viewModelScope.launch {
            runCatching { api.sendFriendRequest(FriendshipCreateDto(profile.id)) }
                .onSuccess { load() }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        busy = false,
                        error = "No se pudo enviar la solicitud.",
                    )
                }
        }
    }

    fun removeFriend() {
        val profile = _ui.value.profile ?: return
        _ui.value = _ui.value.copy(busy = true)
        viewModelScope.launch {
            runCatching { api.removeFriend(profile.id) }
                .onSuccess { load() }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        busy = false,
                        error = "No se pudo eliminar el amigo.",
                    )
                }
        }
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }
}
