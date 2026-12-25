package es.chalkin.app.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.ui.feed.FeedRow
import es.chalkin.app.ui.theme.ChalkinMuted

@Composable
fun UserSessionsScreen(
    onBack: () -> Unit,
    onOpenSession: (Int) -> Unit,
    viewModel: UserSessionsViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text(
                "Sesiones de ${state.username.ifBlank { "usuario" }}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (state.loading) {
            Text("Cargando…", color = ChalkinMuted, modifier = Modifier.padding(20.dp))
        } else if (state.error != null) {
            Text(
                state.error ?: "",
                color = ChalkinMuted,
                modifier = Modifier.padding(20.dp),
            )
        } else if (state.items.isEmpty()) {
            Text(
                "Todavía no hay sesiones.",
                color = ChalkinMuted,
                modifier = Modifier.padding(20.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.padding(horizontal = 20.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            ) {
                items(state.items, key = { it.sessionId }) { item ->
                    FeedRow(
                        item = item,
                        onClick = { onOpenSession(item.sessionId) },
                    )
                }
            }
        }
    }
}
