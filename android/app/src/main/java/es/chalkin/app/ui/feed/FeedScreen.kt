package es.chalkin.app.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.chalkin.app.R
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange

@Composable
fun FeedScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("CHALKIN", style = MaterialTheme.typography.labelMedium, color = ChalkinOrange)
        Text("Feed", style = MaterialTheme.typography.displayMedium)
        Text(
            text = stringResource(R.string.feed_soon),
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkinMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
