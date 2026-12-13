package br.dev.erick.giro.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.BikeRecord
import br.dev.erick.giro.engine.model.DragMetric

/** "Velocidade máxima", "Maior rolê" or the drag metric label. */
fun recordTitle(key: String): String = when (key) {
    BikeRecord.MAX_SPEED_KEY -> "Velocidade máxima"
    BikeRecord.LONGEST_RIDE_KEY -> "Maior rolê"
    else -> DragMetric.parse(key)?.let { Format.metric(it) } ?: key
}

/** The value with its unit: "138 km/h", "42,3 km" or "5,24 s". */
fun recordValue(key: String, value: Double): String = when (key) {
    BikeRecord.MAX_SPEED_KEY -> Format.speedWithUnit(value)
    BikeRecord.LONGEST_RIDE_KEY -> Format.kmWithUnit(value)
    else -> Format.seconds(value)
}

@Composable
fun RecordRow(record: BikeRecord, onClick: () -> Unit) {
    val value = record.value
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = value != null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(recordTitle(record.key), style = MaterialTheme.typography.bodyLarge)
            Text(
                record.at?.let { Format.date(it) } ?: "Ainda sem medição confiável",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            value?.let { recordValue(record.key, it) } ?: "—",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (value != null) FontWeight.Bold else FontWeight.Normal,
            color = if (value != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
