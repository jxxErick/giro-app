package br.dev.erick.giro.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.model.Ride

/** A ride in lists: title, date and the three numbers riders look at first. */
@Composable
fun RideRow(ride: Ride, onClick: () -> Unit, modifier: Modifier = Modifier, bikeName: String? = null) {
    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(ride.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            listOfNotNull(Format.dateTime(ride.startedAt), bikeName).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Metric(Format.kmWithUnit(ride.distanceM))
            Metric(Format.duration(ride.movingTimeMs))
            Metric("média ${Format.speedWithUnit(ride.avgMovingSpeedKmh)}")
            Metric("máx ${Format.speedWithUnit(ride.maxSpeedKmh)}")
        }
    }
}

@Composable
private fun Metric(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge)
}
