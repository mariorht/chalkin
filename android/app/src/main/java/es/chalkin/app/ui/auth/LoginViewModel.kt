package es.chalkin.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(LoginUiState())
    val ui = _ui.asStateFlow()

    fun setEmail(value: String) {
        _ui.value = _ui.value.copy(email = value, error = null)
    }

    fun setPassword(value: String) {
        _ui.value = _ui.value.copy(password = value, error = null)
    }

    fun login(onSuccess: () -> Unit) {
        val state = _ui.value
        if (state.loading) return
        if (state.email.isBlank() || state.password.isBlank()) {
            _ui.value = state.copy(error = "Escribe correo y contraseña")
            return
        }
        _ui.value = state.copy(loading = true, error = null)
        viewModelScope.launch {
            val result = authRepository.login(state.email, state.password)
            if (result.isSuccess) {
                _ui.value = _ui.value.copy(loading = false)
                onSuccess()
            } else {
                _ui.value = _ui.value.copy(
                    loading = false,
                    error = result.exceptionOrNull()?.message ?: "No se pudo iniciar sesión",
                )
            }
        }
    }
}
