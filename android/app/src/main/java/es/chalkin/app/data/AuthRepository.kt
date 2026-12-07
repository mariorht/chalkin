package es.chalkin.app.data

import es.chalkin.app.data.remote.ChalkinApi
import es.chalkin.app.data.remote.LoginRequest
import es.chalkin.app.data.remote.RefreshRequest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

@Singleton
class AuthRepository @Inject constructor(
    private val api: ChalkinApi,
    private val store: AuthStore,
) {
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

    suspend fun refreshProfile(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val user = api.me()
            store.saveProfile(user.username, user.email, user.profilePicture)
            Result.success(Unit)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    fun refreshToken(): String? = store.refreshToken()

    fun logout() {
        store.clear()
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
}
