package es.chalkin.app.ui.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.FriendDto
import es.chalkin.app.data.remote.FriendshipCreateDto
import es.chalkin.app.data.remote.FriendshipRequestDto
import es.chalkin.app.data.remote.UserSearchResultDto
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class FriendsTab { FRIENDS, REQUESTS }

data class FriendsUiState(
    val loading: Boolean = true,
    val tab: FriendsTab = FriendsTab.FRIENDS,
    val query: String = "",
    val searching: Boolean = false,
    val results: List<UserSearchResultDto> = emptyList(),
    val suggestions: List<UserSearchResultDto> = emptyList(),
    val suggestionsHasMore: Boolean = false,
    val suggestionsLoading: Boolean = false,
    val friends: List<FriendDto> = emptyList(),
    val requests: List<FriendshipRequestDto> = emptyList(),
    val error: String? = null,
    val actionInProgress: Int? = null,
)

@HiltViewModel
class FriendsViewModel @Inject constructor(
    private val api: ChalkinApi,
) : ViewModel() {
    private val _ui = MutableStateFlow(FriendsUiState())
    val ui = _ui.asStateFlow()

    private var searchJob: Job? = null

    init {
        reload()
    }

    fun selectTab(tab: FriendsTab) {
        _ui.value = _ui.value.copy(tab = tab)
    }

    fun setQuery(value: String) {
        _ui.value = _ui.value.copy(query = value, error = null)
        searchJob?.cancel()
        if (value.trim().length < 2) {
            _ui.value = _ui.value.copy(results = emptyList(), searching = false)
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            _ui.value = _ui.value.copy(searching = true)
            runCatching { api.searchUsers(value.trim()) }
                .onSuccess { results ->
                    _ui.value = _ui.value.copy(results = results, searching = false)
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        searching = false,
                        error = "No se pudo buscar usuarios.",
                    )
                }
        }
    }

    fun sendRequest(userId: Int) {
        _ui.value = _ui.value.copy(actionInProgress = userId)
        viewModelScope.launch {
            runCatching { api.sendFriendRequest(FriendshipCreateDto(userId)) }
                .onSuccess {
                    _ui.value = _ui.value.copy(query = "", results = emptyList())
                    reload()
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        actionInProgress = null,
                        error = "No se pudo enviar la solicitud.",
                    )
                }
        }
    }

    fun accept(request: FriendshipRequestDto) {
        _ui.value = _ui.value.copy(actionInProgress = request.id)
        viewModelScope.launch {
            runCatching { api.acceptFriendRequest(request.id) }
                .onSuccess { reload() }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        actionInProgress = null,
                        error = "No se pudo aceptar la solicitud.",
                    )
                }
        }
    }

    fun reject(request: FriendshipRequestDto) {
        _ui.value = _ui.value.copy(actionInProgress = request.id)
        viewModelScope.launch {
            runCatching { api.rejectFriendRequest(request.id) }
                .onSuccess { reload() }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        actionInProgress = null,
                        error = "No se pudo rechazar la solicitud.",
                    )
                }
        }
    }

    fun remove(friend: FriendDto) {
        _ui.value = _ui.value.copy(actionInProgress = friend.id)
        viewModelScope.launch {
            runCatching { api.removeFriend(friend.id) }
                .onSuccess { reload() }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        actionInProgress = null,
                        error = "No se pudo eliminar el amigo.",
                    )
                }
        }
    }

    fun loadMoreSuggestions() {
        val state = _ui.value
        if (state.suggestionsLoading || !state.suggestionsHasMore) return
        _ui.value = state.copy(suggestionsLoading = true)
        viewModelScope.launch {
            runCatching { api.friendSuggestions(state.suggestions.size, 10) }
                .onSuccess { response ->
                    val known = state.suggestions.map { it.id }.toSet()
                    _ui.value = _ui.value.copy(
                        suggestions = state.suggestions + response.users
                            .filter { it.id !in known && it.friendshipStatus != "accepted" },
                        suggestionsHasMore = response.hasMore,
                        suggestionsLoading = false,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        suggestionsLoading = false,
                        error = "No se pudieron cargar más sugerencias.",
                    )
                }
        }
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }

    fun reload() {
        viewModelScope.launch {
            runCatching {
                Triple(
                    api.friends(),
                    api.friendRequests(),
                    api.friendSuggestions(0, 10),
                )
            }
                .onSuccess { (friends, requests, suggestions) ->
                    _ui.value = _ui.value.copy(
                        loading = false,
                        friends = friends,
                        requests = requests,
                        suggestions = suggestions.users.filter { it.friendshipStatus != "accepted" },
                        suggestionsHasMore = suggestions.hasMore,
                        actionInProgress = null,
                        error = null,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loading = false,
                        actionInProgress = null,
                        error = "No se pudieron cargar los amigos.",
                    )
                }
        }
    }
}
