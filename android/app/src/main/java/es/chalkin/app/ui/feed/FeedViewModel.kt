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
                val response = api.feed()
                val friends = runCatching { api.friends() }.getOrDefault(emptyList())
                _ui.value = FeedUiState(
                    loading = false,
                    items = response.items,
                    hasFriends = friends.isNotEmpty(),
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
