package es.chalkin.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import es.chalkin.app.ui.ChalkinApp
import es.chalkin.app.ui.theme.ChalkinTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var deepLinkSessionId by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        handleDeepLink(intent)
        setContent {
            ChalkinTheme {
                ChalkinApp(
                    deepLinkSessionId = deepLinkSessionId,
                    onDeepLinkConsumed = { deepLinkSessionId = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "https") return
        if (uri.host != "www.chalkin.es" && uri.host != "chalkin.es") return
        val path = uri.path ?: return
        val match = Regex("^/sessions/(\\d+)/?$").find(path) ?: return
        deepLinkSessionId = match.groupValues[1].toIntOrNull()
    }
}
