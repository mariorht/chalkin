package es.chalkin.app.ui.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.chalkin.app.data.AuthRepository
import es.chalkin.app.data.apiMessage
import es.chalkin.app.data.AuthStore
import es.chalkin.app.data.CatalogRepository
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.DeleteAccountRequest

import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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
    val deleting: Boolean = false,
    val deleted: Boolean = false,
    val deleteError: String? = null,
    val stravaConnected: Boolean = false,
    val stravaBusy: Boolean = false,
    val stravaAuthUrl: String? = null,
    val isAdmin: Boolean = false,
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

    private var skipFirstStravaResume = true

    init {
        viewModelScope.launch {
            val gyms = catalog.gyms.first()
            val strava = runCatching { api.stravaStatus() }.getOrNull()
            _ui.value = _ui.value.copy(
                gyms = gyms,
                stravaConnected = strava?.connected == true,
            )
            val isAdmin = runCatching { api.adminMe() }.isSuccess
            runCatching { api.me() }
                .onSuccess { user ->
                    _ui.value = _ui.value.copy(
                        loading = false,
                        username = user.username,
                        email = user.email,
                        homeGymId = user.homeGymId,
                        profilePicture = user.profilePicture,
                        isAdmin = isAdmin,
                        error = null,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loading = false,
                        username = auth.username().orEmpty(),
                        email = auth.email().orEmpty(),
                        profilePicture = auth.profilePicture(),
                        isAdmin = isAdmin,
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
            val body = buildJsonObject {
                put("username", state.username)
                put("email", state.email)
                put(
                    "home_gym_id",
                    state.homeGymId?.let { JsonPrimitive(it) } ?: JsonNull,
                )
                if (passwordChanged) {
                    put("password", state.newPassword)
                    put("current_password", state.currentPassword)
                }
            }
            val result = runCatching { api.updateProfile(body) }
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
                    error = error.apiMessage("No se pudo guardar el perfil."),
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
                if (bytes.size > 5 * 1024 * 1024) {
                    error("La imagen no puede superar 5 MB.")
                }
                val detected = detectImageMime(bytes)
                    ?: error("Formato no compatible. Usa JPG, PNG, GIF o WebP.")
                val part = MultipartBody.Part.createFormData(
                    "file",
                    "profile.${detected.second}",
                    bytes.toRequestBody(detected.first.toMediaType()),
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
                    error = error.apiMessage("No se pudo subir la foto."),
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
                        error = error.apiMessage("No se pudo quitar la foto."),
                    )
                }
        }
    }

    fun refreshStravaStatus() {
        if (skipFirstStravaResume) {
            skipFirstStravaResume = false
            return
        }
        viewModelScope.launch {
            runCatching { api.stravaStatus() }
                .onSuccess { _ui.value = _ui.value.copy(stravaConnected = it.connected) }
        }
    }

    fun connectStrava() {
        _ui.value = _ui.value.copy(stravaBusy = true, error = null)
        viewModelScope.launch {
            runCatching { api.stravaConnect() }
                .onSuccess {
                    _ui.value = _ui.value.copy(
                        stravaBusy = false,
                        stravaAuthUrl = it.authUrl,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        stravaBusy = false,
                        error = it.apiMessage("No se pudo conectar con Strava."),
                    )
                }
        }
    }

    fun consumeStravaAuthUrl() {
        _ui.value = _ui.value.copy(stravaAuthUrl = null)
    }

    fun disconnectStrava() {
        _ui.value = _ui.value.copy(stravaBusy = true, error = null)
        viewModelScope.launch {
            runCatching { api.stravaDisconnect() }
                .onSuccess {
                    _ui.value = _ui.value.copy(
                        stravaBusy = false,
                        stravaConnected = false,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        stravaBusy = false,
                        error = it.apiMessage("No se pudo desconectar Strava."),
                    )
                }
        }
    }

    fun deleteAccount(password: String, confirmation: String) {
        if (_ui.value.deleting) return
        _ui.value = _ui.value.copy(deleting = true, deleteError = null)
        viewModelScope.launch {
            runCatching {
                api.deleteAccount(DeleteAccountRequest(password, confirmation))
            }.onSuccess {
                _ui.value = _ui.value.copy(deleting = false, deleted = true)
            }.onFailure { error ->
                _ui.value = _ui.value.copy(
                    deleting = false,
                    deleteError = error.apiMessage("No se pudo eliminar la cuenta."),
                )
            }
        }
    }

    fun clearDeleteError() {
        _ui.value = _ui.value.copy(deleteError = null)
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }
}


private fun detectImageMime(bytes: ByteArray): Pair<String, String>? {
    if (bytes.size >= 3 &&
        bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
    ) return "image/jpeg" to "jpg"
    if (bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(
            byteArrayOf(
                0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            )
        )
    ) return "image/png" to "png"
    if (bytes.size >= 6) {
        val head = String(bytes, 0, 6, Charsets.US_ASCII)
        if (head == "GIF87a" || head == "GIF89a") return "image/gif" to "gif"
    }
    if (bytes.size >= 12 &&
        String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
        String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
    ) return "image/webp" to "webp"
    return null
}
