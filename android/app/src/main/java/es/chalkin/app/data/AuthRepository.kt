package es.chalkin.app.data

import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.ForgotPasswordRequest
import es.chalkin.app.data.remote.LoginRequest
import es.chalkin.app.data.remote.RefreshRequest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException

@Singleton
class AuthRepository @Inject constructor(
    private val api: ChalkinApi,
    private val store: AuthStore,
) {
    private val profileMutex = Mutex()
    @Volatile private var lastProfileRefreshMs: Long = 0L
    fun isLoggedIn(): Boolean = store.hasSession()

    fun userId(): Int? = store.userId()

    fun username(): String? = store.username()

    fun email(): String? = store.email()

    fun profilePicture(): String? = store.profilePicture()

    suspend fun login(email: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = api.login(LoginRequest(email.trim(), password))
            val user = response.user
            store.saveSession(
                token = response.accessToken,
                refreshToken = response.refreshToken,
                userId = user?.id,
                username = user?.username,
                email = user?.email,
                profilePicture = user?.profilePicture,
            )
            Result.success(Unit)
        } catch (error: Exception) {
            Result.failure(Exception(loginErrorMessage(error), error))
        }
    }

    suspend fun forgotPassword(email: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val response = api.forgotPassword(ForgotPasswordRequest(email.trim()))
            Result.success(
                response.message.ifBlank { DEFAULT_FORGOT_PASSWORD_MESSAGE }
            )
        } catch (error: Exception) {
            Result.failure(Exception(forgotPasswordErrorMessage(error), error))
        }
    }

    suspend fun refreshProfile(force: Boolean = false): Result<Unit> = profileMutex.withLock {
        val now = System.currentTimeMillis()
        if (!force && now - lastProfileRefreshMs < PROFILE_REFRESH_TTL_MS && store.username() != null) {
            return@withLock Result.success(Unit)
        }
        withContext(Dispatchers.IO) {
            try {
                val user = api.me()
                store.saveProfile(user.username, user.email, user.profilePicture)
                lastProfileRefreshMs = System.currentTimeMillis()
                Result.success(Unit)
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }

    fun refreshToken(): String? = store.refreshToken()

    fun logout() {
        lastProfileRefreshMs = 0L
        store.clear()
    }

    private companion object {
        const val PROFILE_REFRESH_TTL_MS = 10_000L
        const val DEFAULT_FORGOT_PASSWORD_MESSAGE =
            "Si existe una cuenta con ese correo, recibirás un enlace para restablecer la contraseña."
    }

    suspend fun revokeSession(refreshToken: String?) {
        if (refreshToken.isNullOrBlank()) return
        runCatching { api.logout(RefreshRequest(refreshToken)) }
    }

    private fun loginErrorMessage(error: Exception): String {
        if (error is HttpException) {
            return when (error.code()) {
                400, 401, 403 -> "Correo o contraseña incorrectos"
                429 -> "Demasiados intentos. Espera un momento."
                else -> "Error del servidor (${error.code()})"
            }
        }
        return error.message ?: "No se pudo conectar con el servidor"
    }

    private fun forgotPasswordErrorMessage(error: Exception): String {
        if (error is HttpException) {
            return when (error.code()) {
                429 -> "Demasiados intentos. Espera unos minutos."
                422 -> "Escribe un correo válido"
                else -> "No se pudo enviar el correo. Inténtalo de nuevo."
            }
        }
        return "No se pudo conectar con el servidor"
    }
}
