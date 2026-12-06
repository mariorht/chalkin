package es.chalkin.app.ui.gyms

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange

@Composable
fun GymsScreen(viewModel: GymsViewModel = androidx.hilt.navigation.compose.hiltViewModel()) {
    val gyms by viewModel.gyms.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("CHALKIN", style = MaterialTheme.typography.labelMedium, color = ChalkinOrange)
                Text(stringResource(R.string.gyms_title), style = MaterialTheme.typography.headlineLarge)
            }
            IconButton(onClick = viewModel::refresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
            }
        }

        if (gyms.isEmpty()) {
            Text(
                text = stringResource(R.string.gyms_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkinMuted,
                modifier = Modifier.padding(top = 24.dp),
            )
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(gyms, key = { it.id }) { gym ->
                    GymRow(gym = gym, gradesFlow = viewModel.grades(gym.id))
                }
            }
        }
    }
}

@Composable
private fun GymRow(
    gym: GymEntity,
    gradesFlow: kotlinx.coroutines.flow.Flow<List<GradeEntity>>,
) {
    var expanded by remember { mutableStateOf(false) }
    val grades by gradesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(gym.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                gym.location?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = ChalkinMuted,
            )
        }
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            if (grades.isEmpty()) {
                Text("Sin grados en caché", style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    grades.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { grade ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .then(
                                                    Modifier.background(
                                                        runCatching {
                                                            Color(android.graphics.Color.parseColor(grade.colorHex))
                                                        }.getOrDefault(ChalkinMuted)
                                                    )
                                                )
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text(grade.label, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = ChalkinBorder)
        }
    }
}
