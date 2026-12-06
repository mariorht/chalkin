package es.chalkin.app.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange

@Composable
fun StatsScreen(viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.ui.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text("CHALKIN", style = MaterialTheme.typography.labelMedium, color = ChalkinOrange)
        Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StatBlock(
                value = state.stats.sessions.toString(),
                label = stringResource(R.string.stats_sessions),
                modifier = Modifier.weight(1f),
            )
            StatBlock(
                value = state.stats.blocks.toString(),
                label = stringResource(R.string.stats_blocks),
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Año ${state.year} · datos locales",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Las estadísticas completas, el Wrapped y las ligas llegarán en la siguiente fase.",
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkinMuted,
        )
        TextButton(onClick = viewModel::refresh) {
            Text("Actualizar")
        }
    }
}

@Composable
private fun StatBlock(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(value, style = MaterialTheme.typography.displayMedium)
        Text(label, style = MaterialTheme.typography.labelMedium, color = ChalkinMuted)
    }
}
