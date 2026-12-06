package es.chalkin.app.ui.me

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.sync.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MeViewModel @Inject constructor(
    private val auth: AuthRepository,
    sessions: SessionRepository,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {
    val username: String? = auth.username()
    val email: String? = auth.email()
    val profilePicture: String? = auth.profilePicture()

    val pending: StateFlow<Int> = sessions.pendingCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    fun syncNow() {
        syncScheduler.enqueueNow()
    }

    fun logout() {
        auth.logout()
    }
}
