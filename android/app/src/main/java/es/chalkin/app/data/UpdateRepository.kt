package es.chalkin.app.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import es.chalkin.app.BuildConfig
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

data class AppRelease(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val downloadUrl: String,
    val releaseUrl: String,
)

data class UpdateUiState(
    val checking: Boolean = false,
    val available: AppRelease? = null,
    val showDialog: Boolean = false,
    val upToDate: Boolean = false,
    val error: String? = null,
)

/**
 * Checks the latest Android release on GitHub. The GitHub API is used without
 * authentication (public repo) and the result is cached for a few hours to stay
 * well below the unauthenticated rate limit.
 */
@Singleton
class UpdateRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) {
    private val prefs = context.getSharedPreferences("chalkin_updates", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val mutex = Mutex()
    private val _ui = MutableStateFlow(UpdateUiState())
    val ui = _ui.asStateFlow()

    suspend fun check(force: Boolean = false, ignoreDismissed: Boolean = false) {
        if (!force && BuildConfig.DEBUG) return
        mutex.withLock {
            val now = System.currentTimeMillis()
            val lastCheck = prefs.getLong(KEY_LAST_CHECK, 0L)
            if (!force && now - lastCheck < CHECK_INTERVAL_MS) return
            _ui.update { it.copy(checking = true, error = null, upToDate = false) }
            val result = runCatching { fetchLatest() }
            prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
            result.onSuccess { release ->
                val newer = release != null && release.versionCode > BuildConfig.VERSION_CODE
                val dismissed = prefs.getInt(KEY_DISMISSED, 0)
                _ui.update {
                    it.copy(
                        checking = false,
                        available = release.takeIf { newer },
                        showDialog = newer &&
                            (ignoreDismissed || release?.versionCode != dismissed),
                        upToDate = !newer,
                        error = null,
                    )
                }
            }.onFailure {
                android.util.Log.w("UpdateRepository", "No se pudo comprobar la actualización", it)
                _ui.update {
                    it.copy(
                        checking = false,
                        error = "No se pudo comprobar si hay actualizaciones.",
                    )
                }
            }
        }
    }

    fun openDialog() {
        if (_ui.value.available != null) {
            _ui.update { it.copy(showDialog = true) }
        }
    }

    fun dismiss() {
        _ui.value.available?.let { release ->
            prefs.edit().putInt(KEY_DISMISSED, release.versionCode).apply()
        }
        _ui.update { it.copy(showDialog = false) }
    }

    private suspend fun fetchLatest(): AppRelease? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(MANIFEST_URL)
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "Chalkin-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 404) {
                // Todavía no hay ninguna release publicada.
                return@withContext null
            }
            if (!response.isSuccessful) {
                android.util.Log.w("UpdateRepository", "Manifest respondió ${response.code}")
                error("Manifest respondió ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val manifest = json.decodeFromString<UpdateManifest>(body)
            if (manifest.versionCode <= 0 || manifest.versionName.isBlank()) {
                return@withContext null
            }
            AppRelease(
                versionCode = manifest.versionCode,
                versionName = manifest.versionName,
                notes = manifest.notes,
                downloadUrl = manifest.apkUrl.ifBlank { APK_URL },
                releaseUrl = manifest.releaseUrl.ifBlank { RELEASE_URL },
            )
        }
    }

    private companion object {
        const val MANIFEST_URL =
            "https://github.com/mariorht/chalkin/releases/latest/download/version.json"
        const val APK_URL =
            "https://github.com/mariorht/chalkin/releases/latest/download/chalkin.apk"
        const val RELEASE_URL =
            "https://github.com/mariorht/chalkin/releases/latest"
        const val KEY_LAST_CHECK = "last_check"
        const val KEY_DISMISSED = "dismissed_version"
        const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    }
}

@Serializable
private data class UpdateManifest(
    val versionCode: Int = 0,
    val versionName: String = "",
    val apkUrl: String = "",
    val releaseUrl: String = "",
    val notes: String = "",
)
