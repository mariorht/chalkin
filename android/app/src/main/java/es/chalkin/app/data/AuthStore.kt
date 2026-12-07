package es.chalkin.app.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Small encrypted store for the access token and the cached user profile.
 * The token is never written to logs or to the Room database.
 */
@Singleton
class AuthStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "chalkin_secure",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun token(): String? = prefs.getString(KEY_TOKEN, null)

    fun refreshToken(): String? = prefs.getString(KEY_REFRESH, null)

    fun updateAccessToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun updateSessionTokens(accessToken: String, refreshToken: String?) {
        prefs.edit()
            .putString(KEY_TOKEN, accessToken)
            .putString(KEY_REFRESH, refreshToken)
            .apply()
    }

    fun hasSession(): Boolean = !token().isNullOrBlank()

    fun userId(): Int? = prefs.getInt(KEY_USER_ID, 0).takeIf { it > 0 }

    fun username(): String? = prefs.getString(KEY_USERNAME, null)

    fun email(): String? = prefs.getString(KEY_EMAIL, null)

    fun profilePicture(): String? = prefs.getString(KEY_PROFILE_PICTURE, null)

    fun saveSession(
        token: String,
        refreshToken: String?,
        userId: Int?,
        username: String?,
        email: String?,
        profilePicture: String?,
    ) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_REFRESH, refreshToken)
            .putInt(KEY_USER_ID, userId ?: 0)
            .putString(KEY_USERNAME, username)
            .putString(KEY_EMAIL, email)
            .putString(KEY_PROFILE_PICTURE, profilePicture)
            .apply()
    }

    fun saveProfile(username: String?, email: String?, profilePicture: String?) {
        prefs.edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_EMAIL, email)
            .putString(KEY_PROFILE_PICTURE, profilePicture)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_TOKEN = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_USER_ID = "user_id"
        const val KEY_USERNAME = "username"
        const val KEY_EMAIL = "email"
        const val KEY_PROFILE_PICTURE = "profile_picture"
    }
}
