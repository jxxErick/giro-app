package br.dev.erick.giro.ui.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.BikeComparison
import br.dev.erick.giro.dto.StatsPeriod
import br.dev.erick.giro.dto.StatsState
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.ui.chart.BarChart
import br.dev.erick.giro.ui.chart.ChartColors
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.ui.component.StatTile
import br.dev.erick.giro.viewmodel.StatsViewModel

@Composable
fun StatsScreen() {
    val vm: StatsViewModel = viewModel(factory = StatsViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(topBar = { GiroTopBar("Estatísticas") }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Filters in one row group above everything they scope
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        StatsPeriod.entries.forEachIndexed { i, period ->
                            SegmentedButton(
                                selected = state.period == period,
                                onClick = { vm.selectPeriod(period) },
                                shape = SegmentedButtonDefaults.itemShape(i, StatsPeriod.entries.size),
                            ) { Text(period.label) }
                        }
                    }
                    if (state.bikes.size > 1) {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { FilterChip(selected = state.bikeId == null, onClick = { vm.selectBike(null) }, label = { Text("Todas as motos") }) }
                            items(state.bikes, key = { it.id }) { bike ->
                                FilterChip(selected = state.bikeId == bike.id, onClick = { vm.selectBike(bike.id) }, label = { Text(bike.displayName) })
                            }
                        }
                    }
                }
            }
            item { Period(state, vm::selectBucket) }
            if (state.comparison.size >= 2) {
                item { SectionTitle("Motos lado a lado", Modifier.padding(horizontal = 16.dp)) }
                item { Comparison(state.comparison) }
            }
        }
    }
}

@Composable
private fun Period(state: StatsState, onSelect: (Int) -> Unit) {
    val bucket = state.current ?: return
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text(periodName(state.period, bucket.label), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Toque numa barra para ver outro período", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatTile("Distância", Format.km(bucket.distanceM), Modifier.weight(1f), unit = "km")
            StatTile("Em movimento", Format.duration(bucket.movingMs), Modifier.weight(1f))
            StatTile("Rolês", bucket.rides.toString(), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatTile("Máxima", if (bucket.rides > 0) Format.speed(bucket.maxSpeedKmh) else "–", Modifier.weight(1f), unit = "km/h".takeIf { bucket.rides > 0 })
            StatTile("Média em movimento", if (bucket.rides > 0) Format.speed(bucket.avgMovingKmh) else "–", Modifier.weight(2f), unit = "km/h".takeIf { bucket.rides > 0 })
        }
        Text("Km por ${state.period.label.lowercase()}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BarChart(
            values = state.buckets.map { it.distanceM / 1000 },
            labels = state.buckets.map { it.label },
            selected = state.selected,
            onSelect = onSelect,
            color = ChartColors.current.series1,
            description = "Quilômetros por ${state.period.label.lowercase()}. Toque numa barra para ver os números.",
        )
    }
}

private fun periodName(period: StatsPeriod, label: String): String = when (period) {
    StatsPeriod.WEEK -> "Semana de $label"
    StatsPeriod.MONTH -> label.replaceFirstChar { it.uppercase() }
    StatsPeriod.YEAR -> label
}

/** RF43: one column per bike, the best of each row in bold. */
@Composable
private fun Comparison(bikes: List<BikeComparison>) {
    val metrics = listOf(DragMetric.SpeedRange(0, 100), DragMetric.Distance(402), DragMetric.Braking(100))
        .filter { m -> bikes.any { m.key in it.bests } }
    val rows: List<Triple<String, (BikeComparison) -> Double?, Boolean>> = listOf(
        Triple("Km no app", { b: BikeComparison -> b.distanceM / 1000 }, false),
        Triple("Rolês", { b: BikeComparison -> b.rides.toDouble() }, false),
        Triple("Média em movimento", { b: BikeComparison -> b.avgMovingKmh.takeIf { b.rides > 0 } }, false),
        Triple("Máxima", { b: BikeComparison -> b.maxSpeedKmh.takeIf { b.rides > 0 } }, false),
    ) + metrics.map { m -> Triple(Format.metric(m), { b: BikeComparison -> b.bests[m.key] }, true) }

    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Column(Modifier.width(140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("", style = MaterialTheme.typography.labelLarge)
            rows.forEach { (label, _, _) -> Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        bikes.forEach { bike ->
            Column(Modifier.width(110.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(bike.bike.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                rows.forEachIndexed { i, (_, value, lowerIsBetter) ->
                    val v = value(bike)
                    val all = bikes.mapNotNull(value)
                    val best = if (lowerIsBetter) all.minOrNull() else all.maxOrNull()
                    Text(
                        v?.let { formatRow(i, it, lowerIsBetter) } ?: "–",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (v != null && v == best && all.size > 1) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

private fun formatRow(index: Int, value: Double, isTime: Boolean): String = when {
    isTime -> Format.seconds(value)
    index == 0 -> Format.decimal(value, 0) + " km"
    index == 1 -> Format.decimal(value, 0)
    else -> Format.speedWithUnit(value)
}
