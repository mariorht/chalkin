package es.chalkin.app.data

import es.chalkin.app.data.remote.LoginResponse
import es.chalkin.app.data.remote.RefreshRequest
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST

interface RefreshApi {
    @POST("api/auth/refresh")
    fun refresh(@Body body: RefreshRequest): Call<LoginResponse>
}

/**
 * Retries a request once after refreshing the access token. Refresh tokens are
 * stored encrypted; if the refresh fails the session is cleared so the app can
 * ask the user to sign in again.
 */
class TokenAuthenticator(
    private val store: AuthStore,
    private val refreshApi: RefreshApi,
) : Authenticator {
    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        val path = response.request.url.encodedPath
        if (path.endsWith("/auth/login") || path.endsWith("/auth/refresh")) {
            return null
        }
        val failedToken = response.request.header("Authorization")
            ?.removePrefix("Bearer ")
            ?.trim()

        synchronized(lock) {
            val current = store.token()
            if (!current.isNullOrBlank() && current != failedToken) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $current")
                    .build()
            }
            val refreshToken = store.refreshToken()
            if (refreshToken.isNullOrBlank()) return null

            val refreshed = runCatching {
                refreshApi.refresh(RefreshRequest(refreshToken)).execute()
            }.getOrNull()

            if (refreshed == null || !refreshed.isSuccessful) {
                store.clear()
                return null
            }
            val body = refreshed.body() ?: run {
                store.clear()
                return null
            }
            store.updateSessionTokens(body.accessToken, body.refreshToken)
            return response.request.newBuilder()
                .header("Authorization", "Bearer ${body.accessToken}")
                .build()
        }
    }
}
