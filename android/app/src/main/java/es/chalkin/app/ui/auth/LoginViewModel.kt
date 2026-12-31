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
    val forgotVisible: Boolean = false,
    val forgotEmail: String = "",
    val forgotLoading: Boolean = false,
    val forgotError: String? = null,
    val forgotMessage: String? = null,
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

    fun openForgotPassword() {
        val state = _ui.value
        _ui.value = state.copy(
            forgotVisible = true,
            forgotEmail = state.email.trim(),
            forgotLoading = false,
            forgotError = null,
            forgotMessage = null,
        )
    }

    fun dismissForgotPassword() {
        _ui.value = _ui.value.copy(
            forgotVisible = false,
            forgotLoading = false,
            forgotError = null,
            forgotMessage = null,
        )
    }

    fun setForgotEmail(value: String) {
        _ui.value = _ui.value.copy(
            forgotEmail = value,
            forgotError = null,
            forgotMessage = null,
        )
    }

    fun sendForgotPassword() {
        val state = _ui.value
        if (state.forgotLoading) return
        val email = state.forgotEmail.trim()
        if (!EMAIL_REGEX.matches(email)) {
            _ui.value = state.copy(
                forgotError = "Escribe un correo válido",
                forgotMessage = null,
            )
            return
        }
        _ui.value = state.copy(
            forgotLoading = true,
            forgotError = null,
            forgotMessage = null,
        )
        viewModelScope.launch {
            val result = authRepository.forgotPassword(email)
            result.fold(
                onSuccess = { message ->
                    _ui.value = _ui.value.copy(
                        forgotLoading = false,
                        forgotMessage = message,
                    )
                },
                onFailure = { error ->
                    _ui.value = _ui.value.copy(
                        forgotLoading = false,
                        forgotError = error.message ?: "No se pudo enviar el correo",
                    )
                },
            )
        }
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

    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
