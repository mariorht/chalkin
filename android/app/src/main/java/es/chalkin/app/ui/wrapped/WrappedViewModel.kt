package es.chalkin.app.ui.wrapped

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.WrappedDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WrappedUiState(
    val loading: Boolean = true,
    val data: WrappedDto? = null,
    val error: String? = null,
)

@HiltViewModel
class WrappedViewModel @Inject constructor(
    private val api: ChalkinApi,
) : ViewModel() {
    private val _ui = MutableStateFlow(WrappedUiState())
    val ui = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                _ui.value = WrappedUiState(loading = false, data = api.wrapped())
            } catch (error: Exception) {
                _ui.value = WrappedUiState(
                    loading = false,
                    error = "No se pudo cargar tu Wrapped.",
                )
            }
        }
    }
}
