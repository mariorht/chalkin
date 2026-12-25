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
 * stored encrypted; the session is only cleared when the server explicitly
 * rejects the refresh token (401/403), preserving offline sessions across
 * transient network or 5xx failures.
 */
class TokenAuthenticator(
    private val store: AuthStore,
    private val refreshApi: RefreshApi,
) : Authenticator {
    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= MAX_AUTH_RETRIES) {
            return null
        }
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
            }.getOrNull() ?: return null

            if (!refreshed.isSuccessful) {
                if (refreshed.code() == 401 || refreshed.code() == 403) {
                    store.clear()
                }
                return null
            }
            val body = refreshed.body() ?: return null
            store.updateSessionTokens(body.accessToken, body.refreshToken)
            return response.request.newBuilder()
                .header("Authorization", "Bearer ${body.accessToken}")
                .build()
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private companion object {
        const val MAX_AUTH_RETRIES = 2
    }
}
