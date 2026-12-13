package br.dev.erick.giro.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.BikeRecord
import br.dev.erick.giro.service.RecordService
import br.dev.erick.giro.ui.chart.ChartColors
import br.dev.erick.giro.ui.chart.ProfileChart
import br.dev.erick.giro.ui.component.EmptyState
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.Pill
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.ui.component.recordTitle
import br.dev.erick.giro.ui.component.recordValue
import br.dev.erick.giro.ui.theme.Good
import br.dev.erick.giro.viewmodel.RecordHistoryViewModel

@Composable
fun RecordHistoryScreen(onBack: () -> Unit, onOpenRide: (Long) -> Unit, onOpenAttempt: (Long) -> Unit) {
    val vm: RecordHistoryViewModel = viewModel(factory = RecordHistoryViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    val key = state.key
    val lowerIsBetter = key != BikeRecord.MAX_SPEED_KEY && key != BikeRecord.LONGEST_RIDE_KEY
    val best = remember(state.points) { RecordService.bestSoFar(state.points, lowerIsBetter) }
    val steps = remember(state.points) { RecordService.steps(state.points.map { it.at / DAY_MS }, best) }
    // Same-day records read better with the hour than with three equal dates
    val sameDay = state.points.size >= 2 && Format.date(state.points.first().at) == Format.date(state.points.last().at)
    var cursor by remember { mutableStateOf<Int?>(null) }

    Scaffold(topBar = { GiroTopBar(recordTitle(key), onBack = onBack) }) { padding ->
        if (!state.loading && state.points.isEmpty()) {
            EmptyState("Sem histórico", "Este recorde ainda não tem medições confiáveis.", Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 32.dp)) {
            item {
                Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.bikeName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (state.points.size >= 2) {
                        ProfileChart(
                            xs = steps.first,
                            ys = steps.second,
                            color = ChartColors.current.series1,
                            title = "Melhor até a data",
                            formatY = { recordValue(key, it) },
                            formatX = { (it * DAY_MS).toLong().let { ms -> if (sameDay) Format.time(ms) else Format.date(ms) } },
                            cursor = cursor,
                            onCursor = { cursor = it },
                            yFloorZero = false,
                        )
                        Text(
                            if (lowerIsBetter) "Menor é melhor: a linha desce quando o recorde cai." else "A linha sobe a cada recorde novo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item { SectionTitle("Medições") }
            val rows = state.points.indices.reversed().toList()
            itemsIndexed(rows) { _, i ->
                val p = state.points[i]
                // A point set a record when it moved the best-so-far line
                val record = i == 0 || best[i] != best[i - 1]
                val open = { if (lowerIsBetter) onOpenAttempt(p.id) else onOpenRide(p.id) }
                Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Format.dateTime(p.at), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (record) Pill("recorde", Good, Modifier.padding(end = 8.dp))
                    Text(recordValue(key, p.value), style = MaterialTheme.typography.titleMedium, fontWeight = if (record) FontWeight.Bold else FontWeight.Normal)
                }
                HorizontalDivider()
            }
        }
    }
}

private const val DAY_MS = 86_400_000.0
