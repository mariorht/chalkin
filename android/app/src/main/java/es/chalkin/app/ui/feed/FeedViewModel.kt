package es.chalkin.app.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.SyncRepository
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.FeedItemDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FeedUiState(
    val loading: Boolean = true,
    val items: List<FeedItemDto> = emptyList(),
    val hasFriends: Boolean = true,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val api: ChalkinApi,
    private val sessions: SessionRepository,
    private val sync: SyncRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(FeedUiState())
    val ui = _ui.asStateFlow()

    init {
        refresh()
    }

    fun loadMore() {
        val state = _ui.value
        if (state.loadingMore || !state.hasMore) return
        _ui.value = state.copy(loadingMore = true)
        viewModelScope.launch {
            runCatching { api.feed(skip = state.items.size, limit = 20) }
                .onSuccess { response ->
                    val known = state.items.map { it.sessionId }.toSet()
                    _ui.value = _ui.value.copy(
                        items = state.items + response.items.filterNot { it.sessionId in known },
                        hasMore = response.hasMore,
                        loadingMore = false,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loadingMore = false,
                        error = "No se pudo cargar más actividad.",
                    )
                }
        }
    }

    fun openSession(item: FeedItemDto, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            var localId = sessions.localIdForServerId(item.sessionId)
            if (localId == null) {
                runCatching { sync.pullSessions() }
                localId = sessions.localIdForServerId(item.sessionId)
            }
            localId?.let(onReady)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(loading = true, error = null)
            try {
                val response = api.feed(skip = 0, limit = 20)
                val friends = runCatching { api.friends() }.getOrDefault(emptyList())
                _ui.value = FeedUiState(
                    loading = false,
                    items = response.items,
                    hasFriends = friends.isNotEmpty(),
                    hasMore = response.hasMore,
                )
            } catch (error: Exception) {
                _ui.value = _ui.value.copy(
                    loading = false,
                    error = "No se pudo cargar el feed. ¿Tienes conexión?",
                )
            }
        }
    }
}
