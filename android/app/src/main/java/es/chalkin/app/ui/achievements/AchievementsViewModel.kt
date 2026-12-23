package es.chalkin.app.ui.achievements

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.UserAchievementsDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AchievementsUiState(
    val loading: Boolean = true,
    val isOwn: Boolean = true,
    val data: UserAchievementsDto? = null,
    val selectedKey: String? = null,
    val error: String? = null,
)

@HiltViewModel
class AchievementsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val api: ChalkinApi,
) : ViewModel() {
    private val userId: Int = savedStateHandle.get<Int>("userId") ?: -1
    private val initialKey: String = savedStateHandle.get<String>("key").orEmpty()

    private val _ui = MutableStateFlow(
        AchievementsUiState(
            isOwn = userId <= 0,
            selectedKey = initialKey.ifBlank { null },
        )
    )
    val ui = _ui.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(loading = true, error = null)
            runCatching {
                if (userId <= 0) api.myAchievements() else api.userAchievements(userId)
            }
                .onSuccess { dto ->
                    _ui.value = _ui.value.copy(loading = false, data = dto)
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loading = false,
                        error = "No se pudieron cargar los logros.",
                    )
                }
        }
    }

    fun openDetail(key: String) {
        _ui.value = _ui.value.copy(selectedKey = key)
    }

    fun closeDetail() {
        _ui.value = _ui.value.copy(selectedKey = null)
    }
}
