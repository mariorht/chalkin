package es.chalkin.app.ui.sessions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.SectionKicker
import es.chalkin.app.ui.feed.FeedRow
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SessionsScreen(
    onBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onNewSession: () -> Unit,
    viewModel: SessionsViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val groups = rows.groupBy { monthLabel(it.dto.date) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, top = 10.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
            }
            Text(
                "Mis sesiones",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = onNewSession,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Nueva", fontWeight = FontWeight.Bold)
            }
        }

        if (rows.isEmpty()) {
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
                groups.forEach { (month, monthRows) ->
                    item(key = "month-$month") {
                        Spacer(Modifier.height(14.dp))
                        SectionKicker(month)
                        Spacer(Modifier.height(4.dp))
                    }
                    items(monthRows, key = { it.dto.sessionId }) { row ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSession(row.localId) },
                        ) {
                            FeedRow(row.dto)
                            if (monthRows.last().dto.sessionId != row.dto.sessionId) {
                                Hairline()
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun monthLabel(iso: String): String = runCatching {
    val date = LocalDate.parse(iso)
    date.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("es")))
        .uppercase(Locale.forLanguageTag("es"))
}.getOrDefault(iso)
