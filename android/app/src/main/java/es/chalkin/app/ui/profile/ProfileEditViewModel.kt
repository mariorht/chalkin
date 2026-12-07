package es.chalkin.app.ui.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.AuthStore
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.ProfileUpdateDto
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

data class ProfileEditUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val username: String = "",
    val email: String = "",
    val homeGymId: Int? = null,
    val profilePicture: String? = null,
    val gyms: List<GymEntity> = emptyList(),
    val currentPassword: String = "",
    val newPassword: String = "",
    val error: String? = null,
    val saved: Boolean = false,
    val passwordChanged: Boolean = false,
)

@HiltViewModel
class ProfileEditViewModel @Inject constructor(
    private val api: ChalkinApi,
    private val catalog: CatalogRepository,
    private val auth: AuthRepository,
    private val store: AuthStore,
) : ViewModel() {
    private val _ui = MutableStateFlow(ProfileEditUiState())
    val ui = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val gyms = catalog.gyms.first()
            _ui.value = _ui.value.copy(gyms = gyms)
            runCatching { api.me() }
                .onSuccess { user ->
                    _ui.value = _ui.value.copy(
                        loading = false,
                        username = user.username,
                        email = user.email,
                        homeGymId = user.homeGymId,
                        profilePicture = user.profilePicture,
                        error = null,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loading = false,
                        username = auth.username().orEmpty(),
                        email = auth.email().orEmpty(),
                        profilePicture = auth.profilePicture(),
                        error = "Sin conexión: no se pudo cargar el perfil.",
                    )
                }
        }
    }

    fun setUsername(value: String) {
        _ui.value = _ui.value.copy(username = value, error = null)
    }

    fun setEmail(value: String) {
        _ui.value = _ui.value.copy(email = value, error = null)
    }

    fun setHomeGym(id: Int?) {
        _ui.value = _ui.value.copy(homeGymId = id)
    }

    fun setCurrentPassword(value: String) {
        _ui.value = _ui.value.copy(currentPassword = value, error = null)
    }

    fun setNewPassword(value: String) {
        _ui.value = _ui.value.copy(newPassword = value, error = null)
    }

    fun save() {
        val state = _ui.value
        if (state.saving) return
        if (state.username.length < 3) {
            _ui.value = state.copy(error = "El nombre debe tener al menos 3 caracteres.")
            return
        }
        if (state.newPassword.isNotBlank() && state.newPassword.length < 8) {
            _ui.value = state.copy(error = "La contraseña debe tener al menos 8 caracteres.")
            return
        }
        if (state.newPassword.isNotBlank() && state.currentPassword.isBlank()) {
            _ui.value = state.copy(error = "Escribe tu contraseña actual para cambiarla.")
            return
        }
        _ui.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            val passwordChanged = state.newPassword.isNotBlank()
            val result = runCatching {
                api.updateProfile(
                    ProfileUpdateDto(
                        username = state.username,
                        email = state.email,
                        homeGymId = state.homeGymId,
                        password = state.newPassword.takeIf { passwordChanged },
                        currentPassword = state.currentPassword.takeIf { passwordChanged },
                    )
                )
            }
            result.onSuccess { user ->
                store.saveProfile(user.username, user.email, user.profilePicture)
                _ui.value = _ui.value.copy(
                    saving = false,
                    saved = true,
                    passwordChanged = passwordChanged,
                    profilePicture = user.profilePicture,
                )
            }.onFailure { error ->
                _ui.value = _ui.value.copy(
                    saving = false,
                    error = error.message ?: "No se pudo guardar el perfil.",
                )
            }
        }
    }

    fun uploadPicture(context: Context, uri: Uri) {
        _ui.value = _ui.value.copy(saving = true, error = null)
        viewModelScope.launch {
            val result = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("No se pudo leer la imagen")
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val part = MultipartBody.Part.createFormData(
                    "file",
                    "profile." + mime.substringAfter('/', "jpg"),
                    bytes.toRequestBody(mime.toMediaType()),
                )
                api.uploadProfilePicture(part)
            }
            result.onSuccess { user ->
                store.saveProfile(user.username, user.email, user.profilePicture)
                _ui.value = _ui.value.copy(
                    saving = false,
                    profilePicture = user.profilePicture,
                )
            }.onFailure { error ->
                _ui.value = _ui.value.copy(
                    saving = false,
                    error = error.message ?: "No se pudo subir la foto.",
                )
            }
        }
    }

    fun removePicture() {
        _ui.value = _ui.value.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching { api.deleteProfilePicture() }
                .onSuccess { user ->
                    store.saveProfile(user.username, user.email, user.profilePicture)
                    _ui.value = _ui.value.copy(saving = false, profilePicture = null)
                }
                .onFailure { error ->
                    _ui.value = _ui.value.copy(
                        saving = false,
                        error = error.message ?: "No se pudo quitar la foto.",
                    )
                }
        }
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }
}
