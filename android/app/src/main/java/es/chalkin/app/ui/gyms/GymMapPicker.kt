package es.chalkin.app.ui.gyms

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Picks gym coordinates on an OpenStreetMap map, mirroring the web form.
 * Tiles and Leaflet load from the network, which gym editing already needs.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GymMapPickerDialog(
    initialLatitude: Double?,
    initialLongitude: Double?,
    onDismiss: () -> Unit,
    onPick: (Double, Double) -> Unit,
) {
    var picked by remember {
        mutableStateOf(
            initialLatitude?.let { lat -> initialLongitude?.let { lng -> lat to lng } }
        )
    }
    val html = remember(initialLatitude, initialLongitude) {
        mapHtml(initialLatitude ?: 40.4168, initialLongitude ?: -3.7038)
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                webViewClient = WebViewClient()
                destroy()
            }
            webViewRef = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubicación en el mapa") },
        text = {
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(320.dp),
                factory = { context ->
                    WebView(context).apply {
                        webViewRef = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String) {
                                // Some WebViews report a zero-height document inside
                                // dialogs; pin the layout to the real viewport.
                                view.evaluateJavascript(
                                    "(function(){" +
                                        "var h=window.innerHeight;" +
                                        "document.documentElement.style.height=h+'px';" +
                                        "document.body.style.height=h+'px';" +
                                        "var m=document.getElementById('map');" +
                                        "m.style.height=h+'px';" +
                                        "if(window.map){window.map.invalidateSize();}" +
                                        "})()",
                                    null,
                                )
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean {
                                val uri = request.url ?: return true
                                if (uri.scheme == "chalkin" && uri.host == "pick") {
                                    val lat = uri.getQueryParameter("lat")?.toDoubleOrNull()
                                    val lng = uri.getQueryParameter("lng")?.toDoubleOrNull()
                                    if (lat != null && lng != null) {
                                        view.post { picked = lat to lng }
                                    }
                                    return true
                                }
                                // Block all external top-level navigations inside the picker WebView
                                return true
                            }
                        }
                        loadDataWithBaseURL("https://chalkin.local/", html, "text/html", "utf-8", null)
                    }
                },
            )
        },
        confirmButton = {
            TextButton(
                enabled = picked != null,
                onClick = {
                    picked?.let { (lat, lng) -> onPick(lat, lng) }
                    onDismiss()
                },
            ) { Text("Usar ubicación") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

private fun mapHtml(centerLat: Double, centerLng: Double): String = """
    <!DOCTYPE html>
    <html>
    <head>
      <meta name="viewport" content="width=device-width, initial-scale=1.0">
      <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" integrity="sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY=" crossorigin=""/>
      <style>
        html, body { margin: 0; height: 100%; }
        #map { position: absolute; inset: 0; width: 100%; height: 100vh; }
        .hint {
          position: fixed; left: 8px; right: 8px; bottom: 8px; z-index: 1000;
          background: rgba(255,255,255,.94); border-radius: 8px; padding: 6px 10px;
          font: 12px -apple-system, system-ui, sans-serif; color: #374151;
          box-shadow: 0 1px 4px rgba(0,0,0,.2);
        }
      </style>
    </head>
    <body>
      <div id="map"></div>
      <div class="hint">Toca el mapa para marcar la ubicación exacta.</div>
      <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js" integrity="sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo=" crossorigin=""></script>
      <script>
        const map = window.map = L.map('map').setView([$centerLat, $centerLng], 16);
        L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
          maxZoom: 19,
          attribution: '&copy; OpenStreetMap'
        }).addTo(map);
        let marker = null;
        function place(lat, lng) {
          if (marker) marker.setLatLng([lat, lng]);
          else marker = L.marker([lat, lng]).addTo(map);
          location.href = 'chalkin://pick?lat=' + lat + '&lng=' + lng;
        }
        ${if (centerLat != 40.4168 || centerLng != -3.7038) "place($centerLat, $centerLng);" else ""}
        map.on('click', (e) => place(e.latlng.lat, e.latlng.lng));
      </script>
    </body>
    </html>
""".trimIndent()
