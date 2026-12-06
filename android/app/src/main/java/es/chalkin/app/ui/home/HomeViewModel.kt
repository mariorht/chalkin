package es.chalkin.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.sync.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val username: String? = null,
    val sessions: List<SessionWithAscents> = emptyList(),
    val gyms: List<GymEntity> = emptyList(),
    val pending: Int = 0,
    val active: SessionWithAscents? = null,
) {
    fun gymName(gymId: Int?): String =
        gyms.firstOrNull { it.id == gymId }?.name ?: "Entrenamiento en casa"
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val auth: AuthRepository,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {
    private val _startedSession = MutableStateFlow<Long?>(null)
    val startedSession = _startedSession.asStateFlow()

    val ui: StateFlow<HomeUiState> = combine(
        sessions.sessions,
        sessions.pendingCount,
        catalog.gyms,
        MutableStateFlow(auth.username()),
    ) { sessionList, pending, gymList, username ->
        HomeUiState(
            username = username ?: auth.username(),
            sessions = sessionList,
            gyms = gymList,
            pending = pending,
            active = sessionList.firstOrNull { it.session.endedAt == null },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(username = auth.username()),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            auth.refreshProfile()
            catalog.refresh()
            syncScheduler.enqueue()
        }
    }

    fun startSession(gymId: Int?) {
        viewModelScope.launch {
            val id = sessions.startSession(
                gymId = gymId,
                activityType = if (gymId == null) "home" else "gym",
            )
            _startedSession.value = id
        }
    }

    fun consumeStartedSession() {
        _startedSession.value = null
    }

    fun syncNow() {
        syncScheduler.enqueueNow()
    }
}
